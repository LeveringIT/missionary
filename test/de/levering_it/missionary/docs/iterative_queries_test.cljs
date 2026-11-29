(ns de.levering-it.missionary.docs.iterative-queries-test
  "doc/guides/iterative_queries.md"
  (:require [clojure.test :as t]
            [de.levering-it.missionary.core :as m]
            [de.levering-it.missionary.docs.support :refer [run about?]]))

;; squint: (import '(java.util UUID)) / UUID/randomUUID is random-uuid, and
;; the collection has 1000 items instead of 10000: with the API's 10ms latency
;; per page of 10, the guide's 10000 items take over 10s per run.
(def n 1000)

(def uuids (repeatedly n #(random-uuid)))

(def uuid-index
  (loop [uuids uuids
         index  {}]
    (if (seq uuids)
      (recur (rest uuids) (assoc index (first uuids) (rest uuids)))
      index)))

(defn api
  "pages through uuids, 10 at a time. a list-from of :start starts the listing"
  [list-from]
  (let [page (take 10 (if (= :start list-from)
                        uuids (get uuid-index list-from)))]
    (m/sleep 10 {:page page :next (last page)})))

;; ## The antipattern ("This implementation seems to work.")

(defn pages-antipattern
  ([] (pages-antipattern :start))
  ([id]
   (m/ap
     (let [{:keys [page next]} (m/? (api id))             ;; fetch current page and next id
           rest (if (some? next) (pages-antipattern next) m/none)]    ;; recursively build the rest of the flow
       (m/?> (m/reductions {} page rest))))))              ;; prepend the page and emit the result

;; ## The solution

(defn pages
  ([] (pages :start))
  ([id]
   (m/ap
     (loop [id id]
       (let [x (->> [:page :next]
                    (map (m/? (api id)))         ;; fetch current page and next id
                    (remove nil?)                ;; detect end of stream
                    (m/seed)                     ;; seed branches
                    (m/?>))]                     ;; fork the process
         (if (uuid? x) (recur x) x))))))         ;; depending on the branch, emit the value or request more

(t/deftest solution
  (.then (run (->> (pages)
                   (m/eduction (map count))
                   (m/reduce +)))
    (fn [r]
      (t/is (= n (:value r)))                    ;; #_=> 10000 (the guide's n)
      ;; one API call per page of 10, plus the last (empty) page, in sequence
      (t/is (<= (* 10 (inc (/ n 10))) (:ms r))))))

(t/deftest solution-pages-in-order
  (.then (run (m/reduce into [] (pages)))
    (fn [r] (t/is (= (vec uuids) (:value r))))))

(t/deftest antipattern-seems-to-work
  (.then (run (->> (pages-antipattern)
                   (m/eduction (map count))
                   (m/reduce +)))
    (fn [r] (t/is (= n (:value r))))))
