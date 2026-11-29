(ns de.levering-it.missionary.never-test
  (:require [lolcat.core :as lc]
            [lolcat.lib :as l]
            [de.levering-it.missionary.core :as m]
            [clojure.test :as t])
  #?@(:squint [] :default [(:import [missionary Cancelled])]))

;; squint port: upstream imports the class missionary.Cancelled
#?(:squint (def Cancelled m/Cancelled))


(t/deftest simple
  (t/is (= []
          (lc/run
            (l/store
              m/never
              (l/start :main)
              (l/cancel :main
                (l/failed :main #(instance? Cancelled %))))))))
