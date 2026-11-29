(ns de.levering-it.missionary.docs.hello-flow-test
  "doc/tutorials/hello_flow.md"
  (:refer-clojure :exclude [println])
  (:require [clojure.test :as t]
            [de.levering-it.missionary.core :as m]
            [de.levering-it.missionary.docs.support :refer [println run about?]]))

;; squint: (import 'missionary.Cancelled) is m/Cancelled
(def Cancelled m/Cancelled)

;; ## Basic operations

;; A flow producing the 10 first integers
(def input (m/seed (range 10)))

;; A task producing the sum of the 10 first integers
(def sum (m/reduce + input))

(t/deftest sum-test
  (.then (run sum)
    (fn [r] (t/is (= 45 (:value r))))))                        ;; #_=> 45

(t/deftest eduction-test
  (.then (run (m/reduce conj (m/eduction (partition-all 4) input)))
    (fn [r] (t/is (= [[0 1 2 3] [4 5 6 7] [8 9]] (:value r))))))

;; ## Ambiguous evaluation

(def hello-world
  (m/ap
    (println (m/?> (m/seed ["Hello" "World" "!"])))
    (m/? (m/sleep 1000))))

(t/deftest hello-world-test
  (.then (run (m/reduce conj hello-world))
    (fn [r]
      (t/is (= ["Hello" "World" "!"] (:out r)))
      (t/is (= [nil nil nil] (:value r)))
      ;; each branch runs to the end of the body before the next value is pulled
      (t/is (about? 3000 (:ms r))))))

;; ## Preemptive forking

(defn debounce [delay flow]
  (m/ap (let [x (m/?< flow)]                          ;; pull a value preemptively
    (try (m/? (m/sleep delay x))                      ;; emit this value after given delay
         ;; squint: a typed catch catches every error (see README); here only
         ;; Cancelled can be thrown
         (catch Cancelled _ (m/amb>))))))             ;; emit nothing if cancelled

(defn clock [intervals]
  (m/ap (let [i (m/?> (m/seed intervals))]
          (m/? (m/sleep i i)))))

(t/deftest debounce-test
  (.then (run (->> (clock [24 79 67 34 18 9 99 37])
                   (debounce 50)
                   (m/reduce conj)))
    (fn [r] (t/is (= [24 79 9 37] (:value r))))))              ;; #_=> [24 79 9 37]

;; ## Concurrent forking

(t/deftest concurrent-forking-test
  (.then (run (m/reduce conj (m/ap (let [ms (m/?> ##Inf (m/seed [300 100 400 200]))]
                                     (m/? (m/sleep ms ms))))))
    (fn [r]
      (t/is (= [100 200 300 400] (:value r)))                  ;; #_=> [100 200 300 400]
      (t/is (about? 400 (:ms r))))))                           ;; concurrently
