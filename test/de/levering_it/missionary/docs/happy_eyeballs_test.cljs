(ns de.levering-it.missionary.docs.happy-eyeballs-test
  "doc/guides/happy_eyeballs.md"
  (:require [clojure.test :as t]
            [de.levering-it.missionary.core :as m]
            [de.levering-it.missionary.docs.support :refer [run about?]]))

(defn attempt [chosen delay close! connectors]
  (if-some [[connector & connectors] connectors]
    ;; assigning this dataflow variable will trigger next attempt
    (let [trigger (m/dfv)]
      (m/race
        ;; try to connect to endpoing
        (m/sp (try (let [x (m/? connector)
                         y (chosen x)]
                     ;; if another attempt succeeded, close socket before terminate
                     (when-not (identical? x y) (close! x)) y)
                   (catch Throwable e
                     ;; if attempt fails early, trigger next attempt immediately
                     (trigger nil)
                     (throw e))))
        ;; trigger next attempt if still pending after delay
        (m/sp (m/? (m/sleep delay))
              (trigger nil)
              (m/? m/never))
        ;; wait for trigger and recursively try next endpoints
        (m/sp (m/? trigger)
              (m/? (attempt chosen delay close! connectors)))))
    ;; no more endpoint, return a failing task
    (m/race)))

(defn happyeyeballs [delay close! connectors]
  (m/sp
    (try
      (m/? (attempt (m/dfv) delay close! connectors))
      (catch Throwable _
        (throw (ex-info "Unable to reach target."
                 {:delay delay
                  :close! close!
                  :connectors connectors}))))))

;; squint: the guide's test connects to clojure.org with java.net.Socket via
;; m/blk. Here connectors are mock tasks logging [ms event socket], and sockets
;; are keywords.

(def log (atom []))
(def t0 (atom 0))
(defn event! [e x] (swap! log conj [(- (js/Date.now) @t0) e x]))

(defn connector
  "Connects after `ms` with `socket`, or fails if `socket` is :fail."
  [ms socket]
  (m/sp (event! :start socket)
        (try (m/? (m/sleep ms))
             (catch :default e (event! :cancelled socket) (throw e)))
        (if (= :fail socket)
          (do (event! :failed socket) (throw (ex-info "refused" {})))
          (do (event! :connected socket) socket))))

(defn close! [socket] (event! :closed socket))

(defn run-connect [delay connectors]
  (reset! log []) (reset! t0 (js/Date.now))
  (run (happyeyeballs delay close! connectors)))

(defn events [] (mapv (fn [[_ e x]] [e x]) @log))
(defn at [e x] (some (fn [[ms e' x']] (when (and (= e e') (= x x')) ms)) @log))

(t/deftest first-endpoint-connects
  (.then (run-connect 300 [(connector 50 :a) (connector 50 :b)])
    (fn [r]
      (t/is (= :a (:value r)))
      (t/is (= [[:start :a] [:connected :a]] (events)))    ;; :b never tried
      (t/is (about? 50 (:ms r))))))

(t/deftest slow-endpoint-staggered
  ;; :a still pending after the staggering delay: :b is tried, connects first,
  ;; and the pending :a attempt is cancelled
  (.then (run-connect 300 [(connector 1000 :a) (connector 100 :b)])
    (fn [r]
      (t/is (= :b (:value r)))
      (t/is (about? 300 (at :start :b) 30))
      (t/is (= [[:start :a] [:start :b] [:connected :b] [:cancelled :a]] (events)))
      (t/is (about? 400 (:ms r))))))

(t/deftest failure-triggers-next-attempt-immediately
  (.then (run-connect 300 [(connector 50 :fail) (connector 100 :b)])
    (fn [r]
      (t/is (= :b (:value r)))
      (t/is (about? 50 (at :start :b) 30))                  ;; not after 300ms
      (t/is (about? 150 (:ms r))))))

;; The guide says "If every attempt fails, the whole task fails", but its code
;; never terminates then: each level's staggering branch parks on m/never
;; after its delay, and a race fails only when all its tasks have failed. The
;; same code on the JVM with missionary b.48 does the same (checked with
;; (m/timeout ... 3000 :TIMED-OUT) => :TIMED-OUT). The port keeps upstream's
;; behaviour; this test records it.
(t/deftest every-attempt-fails-never-terminates
  (.then (run (m/timeout (happyeyeballs 30 close! [(connector 10 :fail) (connector 10 :fail)]) 500 :timed-out))
    (fn [r] (t/is (= :timed-out (:value r))))))

(t/deftest late-connection-is-closed
  ;; "If another connection succeeds in the interim, returned sockets must be
  ;; closed immediately": :b ignores cancellation (compel) and connects after :a
  (.then (run-connect 300 [(connector 320 :a) (m/compel (connector 30 :b))])
    (fn [r]
      (t/is (= :a (:value r)))
      (t/is (= [[:start :a] [:start :b] [:connected :a] [:connected :b] [:closed :b]] (events)))
      (t/is (about? 330 (:ms r))))))

(t/deftest cancelling-cancels-pending-attempts
  ;; "Cancelling the task triggers cancellation of all pending connection attempts."
  (.then (js/Promise.
           (fn [resolve _]
             (reset! log []) (reset! t0 (js/Date.now))
             (let [cancel ((happyeyeballs 30 close! [(connector 1000 :a) (connector 1000 :b)])
                           #(resolve [:value %]) #(resolve [:error %]))]
               (js/setTimeout cancel 100))))
    (fn [[k e]]
      (t/is (= :error k))
      (t/is (= "Unable to reach target." (ex-message e)))
      (t/is (= #{[:cancelled :a] [:cancelled :b]}
               (set (filter (comp #{:cancelled} first) (events))))))))
