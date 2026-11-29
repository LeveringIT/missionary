(ns de.levering-it.missionary.impl.Rendezvous
  (:require [de.levering-it.missionary.Cancelled :refer [Cancelled]]))

(defn nop [])

(deftype Port [readers writers])

(defn first-of [s]
  (when (pos? (.-size s)) (.-value (.next (.keys s)))))

(defn make []
  (let [p (->Port (js/Set.) (js/Map.))]
    (fn
      ([t]
       (fn [s! f!]
         (if-some [cb (first-of (.-readers p))]
           (do (.delete (.-readers p) cb)
               (cb t) (s! nil) nop)
           (let [cb #(s! nil)]
             (.set (.-writers p) cb t)
             #(when (.delete (.-writers p) cb)
                (f! (Cancelled. "Rendez-vous give cancelled.")))))))
      ([s! f!]
       (if-some [cb (first-of (.-writers p))]
         (let [t (.get (.-writers p) cb)]
           (.delete (.-writers p) cb)
           (cb) (s! t) nop)
         (let [cb #(s! %)]
           (.add (.-readers p) cb)
           #(when (.delete (.-readers p) cb)
              (f! (Cancelled. "Rendez-vous take cancelled.")))))))))
