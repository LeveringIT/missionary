(ns de.levering-it.missionary.seed-test
  (:require [lolcat.core :as lc]
            [lolcat.lib :as l]
            [de.levering-it.missionary.core :as m]
            [clojure.test :as t])
  #?@(:squint [] :default [(:import [missionary Cancelled])]))

;; squint port: upstream imports the class missionary.Cancelled
#?(:squint (def Cancelled m/Cancelled))


(t/deftest seed
  (t/is (= []
          (lc/run
            (l/store
              (m/seed [1 2 3])
              (l/spawn :main
                (l/notified :main))
              (l/transfer :main
                (l/notified :main))
              (l/check #{1})
              (l/cancel :main)
              (l/crash :main
                (l/terminated :main))
              (l/check #(instance? Cancelled %)))))))
