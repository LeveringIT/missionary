(ns ^:no-doc de.levering-it.missionary.impl.Observe
  (:require [de.levering-it.missionary.Cancelled :refer [Cancelled]]
            [de.levering-it.missionary.impl.Util :as u]))

(declare kill transfer)

(deftype Process [notifier terminator unsub value])

(defn kill [^Process ps]
  (when-some [cb (.-notifier ps)]
    (set! (.-notifier ps) nil)
    (try ((.-unsub ps))
         (set! (.-unsub ps) (Cancelled. "Observe cancelled."))
         (catch :default e
           (set! (.-unsub ps) e)))
    (let [x (.-value ps)]
      (set! (.-value ps) nil)
      (when (identical? x ps) (cb)))))

(defn transfer [^Process ps]
  (if (nil? (.-notifier ps))
    (do ((.-terminator ps))
        (throw (.-unsub ps)))
    (let [x (.-value ps)]
      (set! (.-value ps) ps) x)))

(defn run [s n t]
  (let [ps (->Process n t nil nil)]
    (set! (.-value ps) ps)
    (try (set! (.-unsub ps)
           (s (fn [x]
                (when-some [cb (.-notifier ps)]
                  (if (identical? ps (.-value ps))
                    (do (set! (.-value ps) x) (cb))
                    (throw (js/Error. "Can't process event - consumer is not ready.")))))))
         (catch :default e
           (set! (.-unsub ps) e)
           (set! (.-notifier ps) nil)
           (if (identical? ps (.-value ps))
             (n) (set! (.-value ps) ps))))
    (u/iterator ps (fn [ps] (kill ps) nil) transfer)))
