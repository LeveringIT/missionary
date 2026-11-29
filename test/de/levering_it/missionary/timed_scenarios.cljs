(ns de.levering-it.missionary.timed-scenarios
  "Real-timer ap scenarios from upstream test/missionary/core_test.cljc
  (ambiguous, debounce, ambiguous-eval-order, aggregate, aggregate-reduced),
  run as tasks: each resolves with [name pass? value]."
  (:require [de.levering-it.missionary.core :as m]))

(defn run-task [nm pred task timeout]
  (js/Promise.
    (fn [resolve _]
      (let [t (js/setTimeout #(resolve [nm false :timeout]) timeout)
            done (fn [ok v] (js/clearTimeout t) (resolve [nm (pred ok v) v]))]
        (task #(done true %) #(done false %))))))

(defn deb [delay flow]
  (m/ap (let [x (m/?< flow)]
          ;; upstream: (if-try [x (m/? (m/sleep delay x))] x (m/amb))
          (try (m/? (m/sleep delay x))
               (catch :default _ (m/amb))))))

(defn delay-each [delay input]
  (m/ap (m/? (m/sleep delay (m/?> input)))))

(defn ok [p] (fn [ok v] (and ok (p v))))
(defn ko [p] (fn [ok v] (and (not ok) (p v))))

(def scenarios
  [["ambiguous" #(= % [6 19 28 57 87]) 250
    (m/reduce conj (m/ap (let [x (m/amb= 19 57 28 6 87)] (m/? (m/sleep x x)))))]
   ["debounce" #(= % [24 79 9 37]) 500
    (m/reduce conj
      (->> (m/ap (let [n (m/amb 24 79 67 34 18 9 99 37)] (m/? (m/sleep n n))))
           (deb 50)))]
   ["ambiguous-eval-order" #(= % [[1 3] [2 4]]) 50
    (let [counter (partial swap! (atom 0) inc)]
      (m/reduce (fn [r x] (conj r [x (counter)])) []
        (m/ap (m/? (m/sleep (m/amb 0 0) (counter))))))]
   ["aggregate" #(= % [1 2 3]) 50 (m/reduce conj (m/seed [1 2 3]))]
   ["aggregate-reduced" true? 50 (m/reduce (fn [_ _] (reduced true)) nil (m/seed [1 2 3]))]
   ;; extra: ?= (unbounded parallelism), delay-each over seed, empty ap, seed over lazy range
   ["?=" #(= % [6 19 28 57 87]) 250
    (m/reduce conj (m/ap (let [x (m/?= (m/seed [19 57 28 6 87]))] (m/? (m/sleep x x)))))]
   ["delay-each" #(= % [1 2 3]) 200 (m/reduce conj (delay-each 10 (m/seed [1 2 3])))]
   ["empty-ap" #(= % [nil]) 50 (m/reduce conj (m/ap))]
   ["seed-infinite" #(= % [0 1 2 3 4]) 50
    (m/reduce (fn [r x] (if (< x 5) (conj r x) (reduced r))) [] (m/seed (range)))]
   ["ap-rf-throws" #(= "fine" (.-message %)) 50
    (m/reduce (fn [_ _] (throw (js/Error. "fine"))) nil (m/ap))]
   ["cancel-ap" #(instance? m/Cancelled %) 100
    (fn [s f] (let [c ((m/reduce conj (m/ap (m/? (m/sleep 1000 (m/amb 1 2))))) s f)]
                (js/setTimeout c 10) c))]])

(def expected-failures #{"cancel-ap" "ap-rf-throws"})

(-> (js/Promise.all (map (fn [[nm p to t]] (run-task nm ((if (contains? expected-failures nm) ko ok) p) t to)) scenarios))
    (.then (fn [rs]
             (doseq [[nm ok v] rs] (println (if ok "PASS" "FAIL") nm (pr-str v)))
             (when-not (every? second rs) (set! (.-exitCode js/process) 1)))))
