(ns de.levering-it.missionary.none-test
  (:require [lolcat.core :as lc]
            [lolcat.lib :as l]
            [de.levering-it.missionary.core :as m]
            [clojure.test :as t]))

(t/deftest none
  (t/is (= []
          (lc/run
            (l/store
              m/none
              (l/spawn :main
                (l/terminated :main))
              (l/cancel :main))))))
