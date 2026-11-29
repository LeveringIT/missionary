(ns de.levering-it.missionary.jvm-compile-test
  "Compiling code that uses the port inside a JVM process, with squint's JVM
  compiler (no Node, no squint CLI), as an app compiling to JS on the server
  would. The port's and sqcr's macros run in the JVM, passed to squint as its
  :macros option; the compiled code imports the port's runtime JS, which
  `npm run build` precompiles into target/.

  Node only runs the compiled snippets, to check what they print."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [de.levering-it.missionary.core]
            [de.levering-it.sqcr.core]
            [squint.compiler :as squint]))

(defn- macros-of [ns-sym]
  (into {} (keep (fn [[s v]] (when (:macro (meta v)) [s @v]))) (ns-publics ns-sym)))

(defn squint-opts
  "squint compiler options for code requiring the port as `alias`.
  squint's JVM :macros: keyed by namespace (qualified calls, refers, and the
  expansions' own references) and, for aliased calls such as m/sp, also by the
  alias: squint 0.16.214 looks an aliased call up by the alias itself.
  :resolve-ns maps required namespaces to the precompiled runtime under
  target/ (the compiled snippets are written to target/jvm/)."
  [alias]
  (let [m (macros-of 'de.levering-it.missionary.core)]
    {:macros {'de.levering-it.missionary.core m
              alias m
              'de.levering-it.sqcr.core (macros-of 'de.levering-it.sqcr.core)}
     :resolve-ns (fn [ns-sym]
                   (str "../" (-> (str ns-sym) (str/replace "-" "_") (str/replace "." "/")) ".mjs"))}))

(defn- run-node [file]
  (let [p (-> (ProcessBuilder. ["node" (str file)]) (.redirectErrorStream true) (.start))
        out (slurp (.getInputStream p))]
    {:exit (.waitFor p) :out out}))

(defn- compile-and-run
  "Compiles `body` (forms using the port as m) in this JVM, runs it with node,
  returns its printed lines."
  [case-name body]
  (let [src (str "(ns " case-name " (:require [de.levering-it.missionary.core :as m]))\n" body)
        js (squint/compile-string src (squint-opts 'm))
        file (io/file "target" "jvm" (str case-name ".mjs"))]
    (io/make-parents file)
    (spit file js)
    (let [{:keys [exit out]} (run-node file)]
      (is (zero? exit) out)
      (str/split-lines (str/trim out)))))

(deftest sp-and-park
  (is (= ["3"] (compile-and-run "sp"
                 "((m/sp (+ (m/? (m/sleep 10 1)) (m/? (m/sleep 10 2)))) prn prn)"))))

(deftest ap-fork
  (testing "?> with unbounded parallelism"
    (is (= ["[10 20 30]"]
           (compile-and-run "ap"
             "((m/reduce conj (m/ap (let [x (m/?> ##Inf (m/seed [30 10 20]))] (m/? (m/sleep x x))))) prn prn)"))))
  (testing "amb and amb="
    (is (= ["[1 2 3]"] (compile-and-run "amb" "((m/reduce conj (m/ap (m/amb 1 2 3))) prn prn)")))
    (is (= ["[10 20 30]"]
           (compile-and-run "amb_eq"
             "((m/reduce conj (m/ap (let [x (m/amb= 30 10 20)] (m/? (m/sleep x x))))) prn prn)")))))

(deftest switch-debounce
  ;; hello_flow's debounce
  (is (= ["[24 79 9 37]"]
         (compile-and-run "debounce"
           "(defn debounce [delay flow]
              (m/ap (let [x (m/?< flow)]
                      (try (m/? (m/sleep delay x))
                           (catch :default _ (m/amb))))))
            (defn clock [intervals]
              (m/ap (let [i (m/?> (m/seed intervals))] (m/? (m/sleep i i)))))
            ((->> (clock [24 79 67 34 18 9 99 37]) (debounce 50) (m/reduce conj)) prn prn)"))))

(deftest cp-watch
  (is (= ["[10 20]"]
         (compile-and-run "cp"
           "(def a (atom 1))
            ((m/reduce conj (m/eduction (take 2) (m/cp (* 10 (m/?< (m/watch a)))))) prn prn)
            (js/setTimeout #(swap! a inc) 5)"))))

(deftest cancellation
  (is (= ["\"cancelled\""]
         (compile-and-run "cancel"
           "(def c ((m/sp (try (m/? (m/sleep 1000))
                               (catch :default e (if (instance? m/Cancelled e) :cancelled (throw e)))))
                    prn prn))
            (js/setTimeout c 10)")))
  (is (= ["\"timed-out\""]
         (compile-and-run "timeout" "((m/timeout (m/sleep 1000) 10 :timed-out) prn prn)"))))

(deftest errors-and-holding
  (is (= ["\"boom\""]
         (compile-and-run "error"
           "((m/sp (m/? (m/sleep 5)) (throw (js/Error. \"boom\"))) prn #(prn (.-message %)))")))
  (is (= ["[1 2]"]
         (compile-and-run "holding"
           "(def lock (m/sem))
            (def out #js [])
            ((m/join vector
                     (m/sp (m/holding lock (m/? (m/sleep 20)) (.push out 1)))
                     (m/sp (m/holding lock (.push out 2))))
             (fn [_] (prn (vec out))) prn)"))))

(defn -main [& _]
  (let [{:keys [fail error]} (clojure.test/run-tests 'de.levering-it.missionary.jvm-compile-test)]
    (shutdown-agents)
    (System/exit (if (zero? (+ fail error)) 0 1))))
