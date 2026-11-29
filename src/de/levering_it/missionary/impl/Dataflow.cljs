(ns de.levering-it.missionary.impl.Dataflow
  (:require [de.levering-it.missionary.Cancelled :refer [Cancelled]]))

(defn nop [])
(defn send-rf [x cb] (cb x) x)

(deftype Port [bound value watch])

(defn make []
  (let [p (->Port false nil (js/Set.))]
    (fn
      ([t]
       (when-not (.-bound p)
         (set! (.-bound p) true)
         (set! (.-value p) t)
         (let [watch (.-watch p)]
           (set! (.-watch p) nil)
           (.forEach watch (fn [cb] (send-rf t cb)))))
       (.-value p))
      ([s! f!]
       (if (.-bound p)
         (do (s! (.-value p)) nop)
         (let [cb #(s! %)]
           (.add (.-watch p) cb)
           #(when-not (.-bound p)
              (when (.delete (.-watch p) cb)
                (f! (Cancelled. "Dataflow variable dereference cancelled."))))))))))
