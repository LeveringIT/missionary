(ns de.levering-it.missionary.docs.hello-task-test
  "doc/tutorials/hello_task.md"
  (:refer-clojure :exclude [println])
  (:require [clojure.test :as t]
            [de.levering-it.missionary.core :as m]
            [de.levering-it.missionary.docs.support :refer [println run about?]]))

;; ## Hello World

(def hello-world
  (m/sp (println "Hello world !")))

(t/deftest hello-world-test
  (.then (run hello-world)                                    ;; (m/? hello-world)
    (fn [r]
      (t/is (= ["Hello world !"] (:out r)))                   ;; Hello world !
      (t/is (= {:value nil} (select-keys r [:value]))))))     ;; #_=> nil

;; ## Sequential composition

(def nap (m/sleep 1000))

(t/deftest nap-test
  (.then (run nap)
    (fn [r]
      (t/is (contains? r :value))
      (t/is (nil? (:value r)))                                ;; #_ => nil
      (t/is (about? 1000 (:ms r))))))                         ;; after 1 second

(def slowmo-hello-world
  (m/sp (println "Hello")
        (m/? nap)
        (println "World")
        (m/? nap)
        (println "!")))

(t/deftest slowmo-hello-world-test
  (.then (run slowmo-hello-world)
    (fn [r]
      (t/is (= ["Hello" "World" "!"] (:out r)))
      (t/is (contains? r :value))
      (t/is (about? 2000 (:ms r))))))                         ;; after 2 seconds

;; "The top level m/? call is still not allowed though. Use something like
;; (js/Promise. slowmo-hello-world) instead."
(t/deftest slowmo-hello-world-as-promise
  (.then (js/Promise. slowmo-hello-world)
    (fn [x] (t/is (nil? x)))))

;; ## Parallel composition

(def chatty-hello-world
  (m/join vector slowmo-hello-world slowmo-hello-world))

(t/deftest chatty-hello-world-test
  (.then (run chatty-hello-world)
    (fn [r]
      (t/is (= ["Hello" "Hello" "World" "World" "!" "!"] (:out r)))
      (t/is (= [nil nil] (:value r)))                         ;; #_=> [nil nil]
      (t/is (about? 2000 (:ms r))))))                         ;; after 2 seconds

(def unreliable-hello-world
  (m/sp (println "Hello")
        (m/? (m/sleep 500))
        (throw (ex-info "Something went wrong." {}))))

(t/deftest unreliable-hello-world-test
  (.then (run unreliable-hello-world)
    (fn [r]
      (t/is (= ["Hello"] (:out r)))
      (t/is (= "Something went wrong." (ex-message (:error r)))) ;; throws after 500 ms
      (t/is (about? 500 (:ms r))))))

(def unreliable-chatty-hello-world
  (m/join vector slowmo-hello-world unreliable-hello-world))

(t/deftest unreliable-chatty-hello-world-test
  (.then (run unreliable-chatty-hello-world)
    (fn [r]
      (t/is (= ["Hello" "Hello"] (:out r)))
      (t/is (= "Something went wrong." (ex-message (:error r)))) ;; throws after 500 ms
      (t/is (about? 500 (:ms r))))))

(def finally-hello-world
  (m/sp
    (try (println "Hello")
         (m/? nap)
         (println "World")
         (m/? nap)
         (finally
           (println "!")))))

(t/deftest finally-hello-world-test
  (.then (run (m/join vector unreliable-hello-world finally-hello-world))
    (fn [r]
      (t/is (= ["Hello" "Hello" "!"] (:out r)))
      (t/is (= "Something went wrong." (ex-message (:error r)))) ;; throws after 500 ms
      (t/is (about? 500 (:ms r))))))

;; ## Execution model
;; The section's examples block a JVM thread (Thread/sleep) and offload with
;; m/via onto m/blk; neither exists on JS. As on ClojureScript, via is
;; "Unsupported operation.":
(t/deftest via-unsupported
  (.then (run (m/via m/blk :x))
    (fn [r] (t/is (= "Unsupported operation." (ex-message (:thrown r)))))))
