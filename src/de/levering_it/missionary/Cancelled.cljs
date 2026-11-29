(ns de.levering-it.missionary.Cancelled
  "Port of src/missionary/Cancelled.js (a goog.provide'd constructor) as an ES
  module. Plain function constructor (no defclass): squint loads this namespace
  in SCI when it expands missionary.core macros.")

(defn Cancelled [message]
  (this-as this
    (set! (.-message this) message)
    this))
