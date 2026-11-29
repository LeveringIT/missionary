(ns ^:no-doc de.levering-it.missionary.impl.Util
  "Helpers for what squint lacks compared to ClojureScript.

  squint has no IFn protocol: deftype instances are not callable. Upstream
  deftypes implementing IFn/IDeref stay deftypes (internal state, identity,
  instance? checks), and what they hand to users is a closure over them.
  Flow iterators also carry squint's IDeref implementation (a well-known
  symbol), so `(it)` cancels and `@it` transfers, as in missionary.

  Everything here must also load in SCI: squint evaluates the namespaces
  missionary.core requires when it expands missionary.core macros.")

(def ^:private ideref-marker (js/Symbol.for "squint.core/IDeref"))
(def ^:private ideref-deref (js/Symbol.for "squint.core/-deref"))

(defn with-deref
  "Makes fn `f` derefable: dereferencing it runs (transfer ps)."
  [f ps transfer]
  (aset f ideref-marker true)
  (aset f ideref-deref (fn [_] (transfer ps)))
  f)

(defn iterator
  "A flow iterator for process `ps`: calling it runs (cancel ps), dereferencing
  it runs (transfer ps)."
  [ps cancel transfer]
  (with-deref (fn [] (cancel ps)) ps transfer))

(defn iter
  "squint has no `iter`: a hasNext/next iterator (as upstream uses) over the
  JS iterator of squint's `seq`, reading one value ahead. A plain JS object of
  closures: SCI cannot load a deftype with Object methods."
  [coll]
  (let [s (seq coll)
        it (if (nil? s)
             (.values #js [])
             ((aget s js/Symbol.iterator)))
        step #js [(.next it)]]
    #js {:hasNext (fn [] (not (.-done (aget step 0))))
         :next (fn []
                 (let [x (.-value (aget step 0))]
                   (aset step 0 (.next it)) x))}))

(defn ifn
  "squint compiles a call of a local to a direct JS call, so a map, set,
  keyword or other collection used as a function (e.g. the default semigroup
  `{}`, or a keyword key function) fails. squint's `apply` coerces them as
  Clojure would; wrap non-functions once at the API boundary."
  [f]
  (if (fn? f) f (fn [& args] (apply f args))))
