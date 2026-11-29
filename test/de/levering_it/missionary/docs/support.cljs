(ns de.levering-it.missionary.docs.support
  "Helpers for the doc tests (test/missionary/docs): the examples of
  missionary's guides and tutorials (doc/), run and checked against the
  output and results the docs show.

  The examples are kept verbatim where squint allows; every change is marked
  `;; squint:` in the test files. The common ones:
  - `(m/? task)` at top level blocks the calling thread, which JS can't do (as
    the hello-task tutorial says for ClojureScript): it becomes `(run task)`,
    a Promise of the outcome.
  - `println`/`prn` are these recorders, so the printed lines can be checked.
  - `format` (missing in squint) is a shim for the `%2d`/`%s` patterns used."
  (:refer-clojure :exclude [println prn format])
  (:require [clojure.string :as str]))

(def out #js [])

(defn println [& xs] (.push out (str/join " " xs)) nil)

(defn prn [& xs] (.push out (str/join " " (map pr-str xs))) nil)

(defn format [fmt & args]
  (let [args (into-array args)
        i #js [0]]
    (.replace fmt (js/RegExp. "%(\\d*)([ds])" "g")
      (fn [_ width _conv]
        (let [s (str (aget args (aget i 0)))]
          (aset i 0 (inc (aget i 0)))
          (.padStart s (if (= "" width) 0 (js/parseInt width)) " "))))))

(defn run
  "Runs `task` as the docs' top-level (m/? task) would, with fresh output
  capture. A Promise of {:value v} or {:error e}, plus :ms (elapsed) and
  :out (lines printed)."
  [task]
  (.splice out 0)
  (let [t0 (js/Date.now)]
    (js/Promise.
      (fn [resolve _]
        (let [done (fn [k v] (resolve {k v :ms (- (js/Date.now) t0) :out (vec out)}))]
          (try (task #(done :value %) #(done :error %))
               (catch :default e (done :thrown e))))))))

(defn about?
  "Elapsed `ms` matches a duration the docs state: not earlier, at most
  `slack` ms later (timers, scheduling)."
  ([expected ms] (about? expected ms 150))
  ([expected ms slack] (and (<= (- expected 5) ms) (<= ms (+ expected slack)))))
