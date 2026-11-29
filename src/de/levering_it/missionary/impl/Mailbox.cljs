(ns de.levering-it.missionary.impl.Mailbox
  (:require [de.levering-it.missionary.Cancelled :refer [Cancelled]]))

(defn nop [])

(deftype Port [enqueue dequeue readers])

(defn first-of [^js/Set s]
  (when (pos? (.-size s)) (.-value (.next (.values s)))))

(defn make []
  (let [p (->Port (array) (array) (js/Set.))]
    (fn
      ([t]
       (if-some [cb (first-of (.-readers p))]
         (do (.delete (.-readers p) cb) (cb t))
         (do (.push (.-enqueue p) t) nil)))
      ([s! f!]
       (if (zero? (alength (.-dequeue p)))
         (if (zero? (alength (.-enqueue p)))
           (let [cb #(s! %)]
             (.add (.-readers p) cb)
             #(when (.delete (.-readers p) cb)
                (f! (Cancelled. "Mailbox fetch cancelled."))))
           (let [tmp (.-enqueue p)]
             (set! (.-enqueue p) (.-dequeue p))
             (set! (.-dequeue p) (.reverse tmp))
             (s! (.pop tmp)) nop))
         (do (s! (.pop (.-dequeue p))) nop))))))
