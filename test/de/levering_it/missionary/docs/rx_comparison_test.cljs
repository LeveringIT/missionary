(ns de.levering-it.missionary.docs.rx-comparison-test
  "doc/tutorials/rx_comparison.md"
  (:refer-clojure :exclude [println format count])
  (:require [clojure.test :as t]
            [clojure.core :as core]
            [de.levering-it.missionary.core :as m]
            [de.levering-it.missionary.docs.support :refer [println format run]]))

;; squint: the tutorial's `drain` is a macro expanding to a top-level m/?;
;; here it returns the task, run with `run`.
(defn drain [flow] (m/reduce (constantly nil) flow))

(def words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"])

(defn numbered [xs] (vec (map-indexed #(format "%2d. %s" (inc %1) %2) xs)))

(def letters (numbered (mapcat seq words)))                   ;; 1c output
(def distinct-letters (numbered (distinct (mapcat seq words)))) ;; 1d output
(def sorted-letters (numbered (sort (distinct (mapcat seq words))))) ;; 1e output

(defn prints [task expected]
  (.then (run task) (fn [r] (t/is (contains? r :value)) (t/is (= expected (:out r))))))

;; # 1. Staying close

(t/deftest a-hello-world
  (t/is (= " 1. the" (format "%2d. %s" 1 "the")))
  (.then (run (m/reduce (constantly nil) (m/ap (println (m/?> (m/seed ["Hello" "World"]))))))
    (fn [r] (t/is (= ["Hello" "World"] (:out r)))))
  (prints (drain (m/ap (println (m/?> (m/seed ["Hello" "World"])))))
          ["Hello" "World"]))

(t/deftest b-zip-it
  (prints (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
            (drain (m/ap (println (m/?> (m/zip (partial format "%2d. %s")
                                               (m/seed (range 1 100))
                                               (m/seed words)))))))
          [" 1. the" " 2. quick" " 3. brown" " 4. fox" " 5. jumped"
           " 6. over" " 7. the" " 8. lazy" " 9. dog"]))

(t/deftest c-letters
  (t/is (= [" 1. t" " 2. h" " 3. e" " 4. q" " 5. u" " 6. i" " 7. c" " 8. k"] (take 8 letters)))
  (t/is (= ["30. l" "31. a" "32. z" "33. y" "34. d" "35. o" "36. g"] (take-last 7 letters)))
  (prints (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
            (drain (m/ap (println (m/?> (m/zip (partial format "%2d. %s")
                                               (m/seed (range 1 100))
                                               (m/ap (m/?> (m/seed (m/?> (m/seed words)))))))))))
          letters))

(t/deftest c-letters-without-nested-ap
  (.then (run (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
                (drain (m/ap (println (m/?> (m/zip (partial format "%2d. %s")
                                                   (m/seed (range 1 100))
                                                   (m/seed (m/?> (m/seed words))))))))))
    (fn [r]
      (t/is (= [" 1. t" " 2. h" " 3. e" " 1. q" " 2. u" " 3. i" " 4. c" " 5. k"
                " 1. b" " 2. r" " 3. o" " 4. w" " 5. n"]
               (take 13 (:out r)))))))

(t/deftest c-letters-mapcat
  (prints (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
            (drain (m/ap (println (m/?> (m/zip (partial format "%2d. %s")
                                               (m/seed (range 1 100))
                                               (m/seed (mapcat seq words))))))))
          letters))

(t/deftest d-distinct-letters
  (t/is (= (vec (map #(str %2 ". " %1) "thequickbrownfxjmpdvlazyg"
                [" 1" " 2" " 3" " 4" " 5" " 6" " 7" " 8" " 9" "10" "11" "12" "13"
                 "14" "15" "16" "17" "18" "19" "20" "21" "22" "23" "24" "25"]))
           distinct-letters))
  (prints (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
            (drain (m/ap (println (m/?> (m/zip (partial format "%2d. %s")
                                               (m/seed (range 1 100))
                                               (->> (m/ap (m/?> (m/seed (m/?> (m/seed words)))))
                                                    (m/eduction (distinct)))))))))
          distinct-letters))

(t/deftest e-sorted-distinct-letters
  (t/is (= [" 1. a" " 2. b" " 3. c"] (take 3 sorted-letters)))
  (t/is (= ["17. q" "18. r" "19. t" "20. u" "21. v" "22. w" "23. x" "24. y" "25. z"]
           (take-last 9 sorted-letters)))
  (prints (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
            (drain (m/ap (println (m/?> (m/zip (partial format "%2d. %s")
                                               (m/seed (range 1 100))
                                               (->> (m/ap (m/?> (m/seed (m/?> (m/seed words)))))
                                                    (m/reduce conj (sorted-set)) m/? m/seed)))))))
          sorted-letters))

;; ### f) Merge
;; squint: System/currentTimeMillis is js/Date.now, and time is scaled down
;; 50x (ticks of 20ms and 60ms, alternating every 300ms instead of 15s);
;; java.util.Date. is the tick time.
(def scale 50)
(let [start (js/Date.now)]
  (defn is-slow-tick-time [] (-> (js/Date.now) (- start) (mod (/ 30000 scale)) (>= (/ 15000 scale)))))
(defn interval [ms]
  (m/ap (m/? (m/sleep (- (m/?> (m/seed (next (iterate (partial + ms) (js/Date.now)))))
                         (js/Date.now)) :emit))))
(def fast (interval (/ 1000 scale)))
(def slow (interval (/ 3000 scale)))
(def clock (m/ap (m/?> (m/?= (m/seed [(m/eduction (filter (fn [_] (is-slow-tick-time))) slow)
                                      (m/eduction (filter (fn [_] (not (is-slow-tick-time)))) fast)])))))

(t/deftest f-merge
  (let [ticks #js []]
    (.then (run (m/reduce (fn [_ _] (.push ticks (js/Date.now))) nil (m/eduction (take 20) clock)))
      (fn [r]
        (let [gaps (map - (rest ticks) ticks)]
          (t/is (= 20 (alength ticks)))
          ;; "every second for 15 seconds, then every 3 seconds for 15 seconds"
          (t/is (some #(<= 15 % 30) gaps) (str "fast ticks " (vec gaps)))
          (t/is (some #(<= 50 % 70) gaps) (str "slow ticks " (vec gaps)))
          ;; ticks are scheduled at absolute times (iterate from start), so a
          ;; late tick is followed by a shorter gap: no lower bound
          (t/is (every? #(<= % 70) gaps) (str "no gap longer than a slow tick " (vec gaps))))))))

;; ### g) Plug in
;; squint: SomeFeed/SomeListener (Java) are a JS feed object and a #js
;; listener in place of reify; and the tutorial's `:err (throw e)` refers to an
;; unbound `e` (it would not compile on the JVM either): it throws `v`.
(defn feed->flow [feed]
  (let [mbx (m/mbx)]
    (.register feed #js {:priceTick (fn [event] (mbx [:val event]) (when (.isLast event) (mbx [:done])))
                         :error (fn [e] (mbx [:err e]))})
    (m/ap (loop [[t v] (m/? mbx)]
            (case t
              :val (if (m/?> (m/seed [true false])) v (recur (m/? mbx)))
              :err (throw v)
              :done (m/?> m/none))))))

(defn some-feed
  "Emits `events` (prices; the last one isLast) every 5ms, or fails with
  `error` after them."
  [events error]
  #js {:register
       (fn [listener]
         (doseq [[i p] (map-indexed vector events)]
           (js/setTimeout
             #(.priceTick listener #js {:price p :isLast (fn [] (and (nil? error) (= i (dec (core/count events)))))})
             (* 5 (inc i))))
         (when error
           (js/setTimeout #(.error listener error) (* 5 (inc (core/count events))))))})

(t/deftest g-plug-in
  (.then (run (m/reduce conj (m/eduction (map #(.-price %)) (feed->flow (some-feed [1 2 3] nil)))))
    (fn [r] (t/is (= [1 2 3] (:value r))))))

(t/deftest g-plug-in-error
  (.then (run (m/reduce conj (m/eduction (map #(.-price %)) (feed->flow (some-feed [1 2] (ex-info "feed down" {}))))))
    (fn [r] (t/is (= "feed down" (ex-message (:error r)))))))

;; # 2. Diverging

(t/deftest diverging-1b
  (prints (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
            (drain (m/ap (println (m/?> (->> (m/seed words)
                                             (m/eduction (map-indexed #(format "%2d. %s" (inc %1) %2)))))))))
          (numbered words)))

(t/deftest diverging-1c
  (prints (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
            (drain (m/ap (println (m/?> (->> (m/seed words)
                                             (m/eduction (mapcat seq) (map-indexed #(format "%2d. %s" (inc %1) %2)))))))))
          letters))

(t/deftest diverging-1d
  (prints (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
            (drain (m/ap (println (m/?> (->> (m/seed words)
                                             (m/eduction (mapcat seq) (distinct) (map-indexed #(format "%2d. %s" (inc %1) %2)))))))))
          distinct-letters))

(t/deftest diverging-1e
  (prints (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
            (drain (m/ap (println (m/?> (->> (m/seed words)
                                             (m/eduction (mapcat seq) (distinct))
                                             (m/reduce conj (sorted-set)) m/? m/seed
                                             (m/eduction (map-indexed #(format "%2d. %s" (inc %1) %2)))))))))
          sorted-letters))

;; squint: java.util.ArrayList is a JS array
(defn tsort []
  (fn [rf]
    (let [b #js []]
      (fn
        ([] (rf))
        ([result]
         (if (zero? (alength b))
           result
           (let [vs (sort (.slice b)), rt (reduce rf (unreduced result) vs)]
             (.splice b 0)
             (rf rt))))
        ([result input] (.push b input) result)))))

(t/deftest diverging-tsort
  (prints (let [words ["the" "quick" "brown" "fox" "jumped" "over" "the" "lazy" "dog"]]
            (drain (m/ap (println (m/?> (->> (m/seed words)
                                             (m/eduction (mapcat seq) (distinct) (tsort)
                                                         (map-indexed #(format "%2d. %s" (inc %1) %2)))))))))
          sorted-letters))

;; # Comparison to RxJava (RxJava readme examples)
;; squint: the examples offloading onto m/blk or m/cpu with m/via are JVM-only
;; (via is unsupported on JS); in the parallel squares, the computation runs
;; in an sp block instead. Services (warehouse, erp, service) are mocks.

(t/deftest readme-parallel-unordered
  (.then (run (m/reduce conj (m/ap (let [v (m/?= (m/seed (range 1 11)))] (m/? (m/sp (* v v)))))))
    (fn [r] (t/is (= (set (map #(* % %) (range 1 11))) (set (:value r)))))))

(t/deftest readme-parallel-ordered
  (.then (run (m/sp (m/? (apply m/join vector (m/? (m/reduce conj (m/eduction (map #(m/sp (* % %))) (m/seed (range 1 11)))))))))
    (fn [r] (t/is (= (mapv #(* % %) (range 1 11)) (:value r))))))

(defn get-inventory [_warehouse] (m/ap (m/? (m/sleep 5 (m/?> (m/seed [{:id 1 :name "nut"} {:id 2 :name "bolt"}]))))))
(defn get-demand [_erp item] (m/sleep 5 (* 10 (:id item))))

(t/deftest readme-flatmap-inventory
  (.then (run (let [inventory (get-inventory :warehouse)]
                (->> (m/ap (let [item (m/?> inventory), demand (m/? (get-demand :erp item))] {:item item :demand demand}))
                     (m/reduce (fn [_ {:keys [item demand]}] (println "Item" (:name item) "has demand" demand)) nil))))
    (fn [r] (t/is (= ["Item nut has demand 10" "Item bolt has demand 20"] (:out r))))))

(defn api-call [_service] (m/sleep 5 1))
(defn another-api-call [_service x] (m/sleep 5 (* 10 x)))
(defn final-call [_service x] (m/sleep 5 (+ x 1)))
(defn final-call-both [_service x y] (m/sleep 5 [x y]))

(t/deftest readme-chained-tasks
  (.then (run (m/sp (->> (api-call :service) m/? (another-api-call :service) m/? (final-call :service) m/?)))
    (fn [r] (t/is (= 11 (:value r))))))

(defn api-call-flow [_service] (m/seed [1 2]))
(defn another-api-call-flow [_service x] (m/seed [(* 10 x)]))
(defn final-call-flow [_service x] (m/seed [(+ x 1)]))

(t/deftest readme-chained-flows
  (.then (run (m/reduce conj (m/ap (->> (api-call-flow :service) m/?> (another-api-call-flow :service) m/?> (final-call-flow :service) m/?>))))
    (fn [r] (t/is (= [11 21] (:value r))))))

(t/deftest readme-earlier-values
  (.then (run (m/sp (let [value (m/? (api-call :service)), next (m/? (another-api-call :service value))]
                      (m/? (final-call-both :service value next)))))
    (fn [r] (t/is (= [1 10] (:value r))))))

(t/deftest readme-and-then
  (.then (run (let [source-flow (m/seed (range 3)) some-task (m/sleep 5 42)]
                (m/sp (m/? (m/reduce (constantly nil) source-flow)) (str (m/? some-task)))))
    (fn [r] (t/is (= "42" (:value r))))))

;; squint: `count` shadows clojure.core/count, as in the tutorial
(def count (atom 0))
(t/deftest readme-count
  (.then (run (m/reduce (fn [_ _] (swap! count inc)) nil (m/seed (range 1 11))))
    (fn [_]
      (println @count)
      (t/is (= 10 @count)))))
