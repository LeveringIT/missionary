(ns runner
  (:require [clojure.test :as t]
            [lolcat.lib]
            [de.levering-it.missionary.absolve-test]
            [de.levering-it.missionary.ap-test]
            [de.levering-it.missionary.attempt-test]
            [de.levering-it.missionary.buffer-test]
            [de.levering-it.missionary.compel-test]
            [de.levering-it.missionary.core-test]
            [de.levering-it.missionary.cp-test]
            [de.levering-it.missionary.dfv-test]
            [de.levering-it.missionary.eduction-test]
            [de.levering-it.missionary.group-by-test]
            [de.levering-it.missionary.join-test]
            [de.levering-it.missionary.latest-test]
            [de.levering-it.missionary.mbx-test]
            [de.levering-it.missionary.never-test]
            [de.levering-it.missionary.none-test]
            [de.levering-it.missionary.observe-test]
            [de.levering-it.missionary.propagator-test]
            [de.levering-it.missionary.race-test]
            [de.levering-it.missionary.rdv-test]
            [de.levering-it.missionary.reduce-test]
            [de.levering-it.missionary.reductions-test]
            [de.levering-it.missionary.relieve-test]
            [de.levering-it.missionary.sample-test]
            [de.levering-it.missionary.seed-test]
            [de.levering-it.missionary.sem-test]
            [de.levering-it.missionary.sp-test]
            [de.levering-it.missionary.store-test]
            [de.levering-it.missionary.watch-test]
            [de.levering-it.missionary.zip-test]))

;; Fails unless the whole run completes successfully: a test whose Promise
;; never settles would otherwise end the process early with exit code 0.
(set! (.-exitCode js/process) 1)

(let [r (t/run-tests 'lolcat.lib 'de.levering-it.missionary.absolve-test 'de.levering-it.missionary.ap-test 'de.levering-it.missionary.attempt-test 'de.levering-it.missionary.buffer-test 'de.levering-it.missionary.compel-test 'de.levering-it.missionary.core-test 'de.levering-it.missionary.cp-test 'de.levering-it.missionary.dfv-test 'de.levering-it.missionary.eduction-test 'de.levering-it.missionary.group-by-test 'de.levering-it.missionary.join-test 'de.levering-it.missionary.latest-test 'de.levering-it.missionary.mbx-test 'de.levering-it.missionary.never-test 'de.levering-it.missionary.none-test 'de.levering-it.missionary.observe-test 'de.levering-it.missionary.propagator-test 'de.levering-it.missionary.race-test 'de.levering-it.missionary.rdv-test 'de.levering-it.missionary.reduce-test 'de.levering-it.missionary.reductions-test 'de.levering-it.missionary.relieve-test 'de.levering-it.missionary.sample-test 'de.levering-it.missionary.seed-test 'de.levering-it.missionary.sem-test 'de.levering-it.missionary.sp-test 'de.levering-it.missionary.store-test 'de.levering-it.missionary.watch-test 'de.levering-it.missionary.zip-test)]
  (.then (js/Promise.resolve r)
    (fn [m] (set! (.-exitCode js/process) (if (t/successful? m) 0 1)))))
