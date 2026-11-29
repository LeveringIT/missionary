(ns de.levering-it.missionary.impl.Store
  (:require [de.levering-it.missionary.Cancelled :refer [Cancelled]]
            [de.levering-it.missionary.impl.Util :as u]))

(declare freeze append spawn cancel transfer)

(deftype Frozen [failed result])

;; upstream: Frozen's IFn
(defn thaw [^Frozen f]
  (if ^boolean (.-failed f)
    (throw (.-result f)) (.-result f)))

(deftype Port [sg state])

(deftype Reader [port step done state last])

;; upstream: Call, an iterator whose cancel does nothing
(defn call [done thunk]
  (u/with-deref (fn []) nil (fn [_] (done) (thunk))))

(def over (js-obj))
(def zero (js-obj))

(defn concurrent []
  (throw (js/Error. "Concurrent store reader.")))

(defn terminate [^Reader reader last]
  (let [^Port port (.-port reader)]
    (set! (.-state port) last)
    (set! (.-last reader) zero)))

(defn freeze [^Port port]
  (let [s (.-state port)]
    (if (instance? Reader s)
      (let [^Reader reader s
            t (.-state reader)]
        (if (identical? t zero)
          (do (set! (.-state reader) over)
              (terminate reader (->Frozen false (.-last reader)))
              ((.-done reader)))
          (when-not (instance? Frozen t)
            (set! (.-state reader) (->Frozen false t)))))
      (when-not (instance? Frozen s)
        (set! (.-state port) (->Frozen false s))))))

(defn collapse [^Port port x y]
  (try ((.-sg port) x y)
       (catch :default e
         (->Frozen true e))))

(defn append [^Port port x]
  (let [s (.-state port)]
    (if (instance? Reader s)
      (let [^Reader reader s
            t (.-state reader)]
        (if (identical? t zero)
          (do (set! (.-state reader) x)
              ((.-step reader)))
          (when-not (instance? Frozen t)
            (set! (.-state reader) (collapse port t x)))))
      (when-not (instance? Frozen s)
        (set! (.-state port) (collapse port s x))))))

(defn accumulate [^Reader reader y]
  (let [^Port port (.-port reader)
        x (.-last reader)]
    (if (identical? zero x)
      y ((.-sg port) x y))))

(defn cancel [^Reader reader]
  (let [t (.-state reader)]
    (when-not (identical? over t)
      (set! (.-state reader) over)
      (if (identical? zero t)
        (do (terminate reader (.-last reader))
            ((.-step reader)))
        (try (terminate reader
               (if (instance? Frozen t)
                 (->Frozen false (accumulate reader (thaw t)))
                 (accumulate reader t)))
             (catch :default e
               (terminate reader
                 (->Frozen true e))))))))

(defn transfer [^Reader reader]
  (let [t (.-state reader)]
    (if (identical? over t)
      (do ((.-done reader))
          (throw (Cancelled. "Store reader cancelled.")))
      (try (if (instance? Frozen t)
             (let [x (thaw t)
                   r (accumulate reader x)]
               (set! (.-state reader) over)
               (terminate reader (->Frozen false r))
               ((.-done reader)) x)
             (let [r (accumulate reader t)]
               (set! (.-state reader) zero)
               (set! (.-last reader) r) t))
           (catch :default e
             (set! (.-state reader) over)
             (terminate reader (->Frozen true e))
             ((.-done reader)) (throw e))))))

(defn spawn [^Port port step done]
  (step)
  (let [s (.-state port)]
    (if (instance? Reader s)
      (call done concurrent)
      (if (instance? Frozen s)
        (call done #(thaw s))
        (u/iterator (set! (.-state port) (->Reader port step done s zero)) cancel transfer)))))

(defn make [sg state]
  (let [port (->Port sg state)]
    (fn
      ([] (freeze port))
      ([x] (append port x))
      ([step done] (spawn port step done)))))
