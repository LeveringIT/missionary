(ns de.levering-it.missionary.impl.Semaphore
  (:require [de.levering-it.missionary.Cancelled :refer [Cancelled]]))

(defn nop [])

(deftype Port [available readers])

(defn first-of [s]
  (when (pos? (.-size s)) (.-value (.next (.values s)))))

(defn make [n]
  (let [p (->Port n (js/Set.))]
    (fn
      ([]
       (if-some [cb (first-of (.-readers p))]
         (do (.delete (.-readers p) cb) (cb))
         (do (set! (.-available p) (inc (.-available p))) nil)))
      ([s! f!]
       (if (zero? (.-available p))
         (let [cb #(s! nil)]
           (.add (.-readers p) cb)
           #(when (.delete (.-readers p) cb)
              (f! (Cancelled. "Semaphore acquire cancelled."))))
         (do (set! (.-available p) (dec (.-available p)))
             (s! nil) nop))))))
