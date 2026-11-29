(ns ^:no-doc de.levering-it.missionary.impl.Watch
  (:require [de.levering-it.missionary.Cancelled :refer [Cancelled]]
            [de.levering-it.missionary.impl.Util :as u]))

(declare kill transfer)
(deftype Process [notifier terminator reference value key])

(def ids #js [0])
(defn next-key []
  (str "de.levering-it.missionary.impl.Watch/" (aset ids 0 (inc (aget ids 0)))))

(defn watch [^Process ps _ _ curr]
  (when-some [cb (.-notifier ps)]
    (let [x (.-value ps)]
      (set! (.-value ps) curr)
      (when (identical? x ps) (cb)))))

(defn kill [^Process ps]
  (when-some [cb (.-notifier ps)]
    (set! (.-notifier ps) nil)
    (let [x (.-value ps)]
      (set! (.-value ps) nil)
      (when (identical? x ps) (cb)))))

(defn transfer [^Process ps]
  (if (nil? (.-notifier ps))
    (do ((.-terminator ps))
        (remove-watch (.-reference ps) (.-key ps))
        (throw (Cancelled. "Watch cancelled.")))
    (let [x (.-value ps)]
      (set! (.-value ps) ps) x)))

(defn run [r n t]
  (let [ps (->Process n t r @r (next-key))]
    (add-watch r (.-key ps) (fn [_ ref prev curr] (watch ps ref prev curr)))
    (n) (u/iterator ps (fn [ps] (kill ps) nil) transfer)))
