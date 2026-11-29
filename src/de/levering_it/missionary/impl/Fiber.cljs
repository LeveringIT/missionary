(ns ^:no-doc de.levering-it.missionary.impl.Fiber)

(defprotocol Fiber
  (park [_ t])
  (swich [_ f])
  (fork [_ p f])
  (check [_])
  (unpark [_]))

(deftype Default []
  Fiber
  (park [_ _] (throw (js/Error. "Unsupported operation.")))
  (swich [_ _] (throw (js/Error. "Unsupported operation.")))
  (fork [_ _ _] (throw (js/Error. "Unsupported operation.")))
  (check [_] (throw (js/Error. "Unsupported operation.")))
  (unpark [_] (throw (js/Error. "Unsupported operation."))))

;; Upstream: (def fiber (->Default)), set! from other namespaces. ES module
;; imports are read-only bindings, so the current fiber lives in a box.
(def state #js {:fiber (->Default)})

(defn current [] (.-fiber state))
