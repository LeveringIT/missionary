(ns de.levering-it.missionary.docs.retry-backoff-test
  "doc/guides/retry_backoff.md"
  (:refer-clojure :exclude [prn])
  (:require [clojure.test :as t]
            [de.levering-it.missionary.core :as m]
            [de.levering-it.missionary.docs.support :refer [prn run about?]]))

(def delays                          ;; Our backoff strategy :
  (->> 1000                          ;; first retry is delayed by 1 second
       (iterate (partial * 2))       ;; exponentially grow delay
       (take 5)))                    ;; give up after 5 retries

;; squint: the guide's request fails at random, (zero? (rand-int 6)); to check
;; the guide's run (3 attempts, then :success) it fails as many times as given.
(defn request-failing [n]            ;; A mock request to exercise the strategy.
  (let [attempts (atom 0)]
    (m/sp
      (prn :attempt)
      (if (> (swap! attempts inc) n)
        :success
        (throw (ex-info "failed." {:worth-retrying true}))))))

(defn backoff [request delays]
  (if-some [[delay & delays] (seq delays)]
    (m/sp
      ;; squint: (catch Exception e ...) — a typed catch catches every error in
      ;; squint, so the guide's code is unchanged
      (try (m/? request)
           (catch Exception e
             (if (-> e ex-data :worth-retrying)
               (do (m/? (m/sleep delay))
                   (m/? (backoff request delays)))
               (throw e)))))
    request))

(t/deftest guide-run
  (.then (run (backoff (request-failing 2) delays))
    (fn [r]
      ;; squint: keywords are strings, so (prn :attempt) prints "attempt"
      (t/is (= (repeat 3 (pr-str :attempt)) (:out r)))        ;; :attempt x3
      (t/is (= :success (:value r)))                          ;; #=> :success
      (t/is (about? 3000 (:ms r))))))                         ;; 1s, then 2s

(t/deftest gives-up-after-the-last-delay
  ;; squint: the guide's delays sum to 31s; same strategy, 10ms base
  (.then (run (backoff (request-failing 100) (take 5 (iterate (partial * 2) 10))))
    (fn [r]
      (t/is (= 6 (count (:out r))))                           ;; 1 + 5 retries
      (t/is (= "failed." (ex-message (:error r))))
      (t/is (about? 310 (:ms r))))))

(t/deftest business-errors-are-not-retried
  (.then (run (backoff (m/sp (prn :attempt) (throw (ex-info "business" {}))) delays))
    (fn [r]
      (t/is (= [(pr-str :attempt)] (:out r)))
      (t/is (= "business" (ex-message (:error r))))
      (t/is (about? 0 (:ms r) 50)))))
