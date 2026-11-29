(ns de.levering-it.missionary.impl.Seed
  (:require [de.levering-it.missionary.Cancelled :refer [Cancelled]]
            [de.levering-it.missionary.impl.Util :as u]))

(declare cancel transfer)
(deftype Process
  [iterator notifier terminator])

(defn cancel [^Process ps]
  (set! (.-iterator ps) nil))

(defn more [^Process ps i]
  (if (.hasNext i)
    ((.-notifier ps))
    (do (set! (.-iterator ps) nil)
        ((.-terminator ps)))))

(defn transfer [^Process ps]
  (if-some [i (.-iterator ps)]
    (let [x (.next i)]
      (more ps i) x)
    (do ((.-terminator ps))
        (throw (Cancelled. "Seed cancelled")))))

(defn run [coll n t]
  (let [i (u/iter coll)
        ps (->Process i n t)]
    (more ps i) (u/iterator ps cancel transfer)))
