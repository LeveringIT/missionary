(ns slow-runner
  "The slow suite: the examples of missionary's guides and tutorials (doc/),
  which keep the docs' delays (about 20s)."
  (:require [clojure.test :as t]
            [de.levering-it.missionary.docs.hello-task-test]
            [de.levering-it.missionary.docs.hello-flow-test]
            [de.levering-it.missionary.docs.rx-comparison-test]
            [de.levering-it.missionary.docs.happy-eyeballs-test]
            [de.levering-it.missionary.docs.iterative-queries-test]
            [de.levering-it.missionary.docs.retry-backoff-test]))

;; Fails unless the whole run completes successfully: a test whose Promise
;; never settles would otherwise end the process early with exit code 0.
(set! (.-exitCode js/process) 1)

(let [r (t/run-tests 'de.levering-it.missionary.docs.hello-task-test
                     'de.levering-it.missionary.docs.hello-flow-test
                     'de.levering-it.missionary.docs.rx-comparison-test
                     'de.levering-it.missionary.docs.happy-eyeballs-test
                     'de.levering-it.missionary.docs.iterative-queries-test
                     'de.levering-it.missionary.docs.retry-backoff-test)]
  (.then (js/Promise.resolve r)
    (fn [m] (set! (.-exitCode js/process) (if (t/successful? m) 0 1)))))
