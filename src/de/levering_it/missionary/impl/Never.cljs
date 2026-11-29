(ns de.levering-it.missionary.impl.Never
  (:require [de.levering-it.missionary.Cancelled :refer [Cancelled]]))

(declare cancel)
(deftype Process [f ^boolean alive])

(defn cancel [^Process ps]
  (when (.-alive ps)
    (set! (.-alive ps) false)
    ((.-f ps) (Cancelled. "Never cancelled."))))

(defn run [f] (let [ps (->Process f true)] (fn [] (cancel ps))))
