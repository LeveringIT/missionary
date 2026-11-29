(ns de.levering-it.missionary.impl.Sleep (:require [de.levering-it.missionary.Cancelled :refer [Cancelled]]))
(deftype Process [failure handler ^boolean pending])
(defn cancel [^Process s]
  (when (.-pending s)
    (set! (.-pending s) false)
    (js/clearTimeout (.-handler s))
    ((.-failure s) (Cancelled. "Sleep cancelled."))))
(defn run [d x s f]
  (let [slp (->Process f nil true)]
    (set! (.-handler slp) (js/setTimeout #(do (set! (.-pending slp) false) (s x)) d))
    (fn [] (cancel slp))))
