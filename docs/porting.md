# Porting notes

What differs from upstream missionary, and why. Upstream: commit `a10f8ca`
(2026-11-05). squint 0.16.214, sqcr 0.2.1.

## Files

Ported from upstream commit `a10f8ca`; maintained by hand from there. To take
an upstream change, apply its diff to the corresponding files below and keep
the changes listed in this document.

| Files | Source |
| --- | --- |
| `src/de/levering_it/missionary/impl/*.cljs`, except `Fiber`, `Sequential`, `Sleep`, `Util` | upstream `src/missionary/impl/*.cljs`, with the changes below |
| `src/de/levering_it/missionary/impl/Fiber.cljs`, `Sequential.cljs`, `Sleep.cljs` | upstream, with the changes below |
| `src/de/levering_it/missionary/impl/Util.cljs` | new: helpers for what squint lacks |
| `src/de/levering_it/missionary/core.cljc` | upstream, `ns` form changed, user functions coerced (`ifn`), runtime forms `#?(:squint ...)` (see below) |
| `src/de/levering_it/missionary/Cancelled.cljs` | rewrite of upstream `Cancelled.js` |
| `test/de/levering_it/missionary/*_test.cljc`, `test/runner.cljs` | upstream `test/missionary/*_test.cljc`, with the test changes below |
| `test/de/levering_it/missionary/tck.cljc`, `test/lolcat/*.cljc` | upstream, with the test changes below |
| `test/de/levering_it/missionary/timed_scenarios.cljs` | new: real-timer scenarios |
| `test/de/levering_it/missionary/docs/*_test.cljs` | new: upstream's `doc/` examples, see below |

## Namespaces

Upstream's `missionary.*` namespaces are `de.levering-it.missionary.*`
(files under `src/de/levering_it/missionary`, tests under
`test/de/levering_it/missionary`), so the port can't clash with upstream.
Only namespace symbols in code were renamed: docstrings and comments keep
upstream's text (`missionary.Cancelled`, `(require '[missionary.core :as m])`
in examples), as do `(:import ...)` forms in the `:default` branches, which
name upstream's JVM/ClojureScript classes. `lolcat.*` (upstream's test
harness) keeps its name.

## Changes to the implementation

Each is forced by squint; the algorithms are untouched.

1. **No `IFn`.** deftypes stay (internal state, identity, `instance?`); what
   upstream hands out as the deftype instance is now a closure over it:
   task processes are cancel thunks, flow iterators are cancel thunks carrying
   squint's `IDeref` implementation (`Util/iterator`), ports (`dfv`, `mbx`,
   `rdv`, `sem`, `store`) and publishers are multi-arity functions. Where the
   instance was both an iterator and something else (`GroupBy`'s process is
   also the group flow in each `[k group]` pair), the closure is stored on the
   process.
2. **`set!` of another namespace's var** throws (ES module bindings are
   read-only): the current fiber lives in a box, `(.-fiber Fiber/state)`.
3. **SCI loads missionary.core's dependencies** when squint expands its
   macros, so every impl namespace must load in SCI: no `defclass`, no
   deftype with `Object` methods (`Util/iter` is a `#js {}` of closures).
   The macros stay in `missionary.core` (macros `:require-macros`'d from
   another namespace are not reachable through the `m/` alias).
4. **Missing core functions:** `iter` (`Util/iter`, over squint's `seq`),
   `make-array` (`js/Array.`), `js-mod` (`rem`, on non-negative indices).
5. **`.apply` on combinators** (`join`, `latest`, `sample`, `zip`) is
   `apply`, so maps and keywords work as in Clojure (`(m/join {} ...)`).
6. **Collections as functions:** user-supplied functions are coerced once in
   `core.cljc` (`Util/ifn`), since squint calls a local directly.
7. **Persistent sets/maps of callbacks** (`dfv`, `mbx`, `rdv`, `sem`) are
   mutable `js/Set`/`js/Map`: squint maps stringify function keys, and squint
   sets copy on every `conj`/`disj`. Waiting readers are served in insertion
   order (upstream: hash order; neither is specified).
8. **Loop closures:** `RaceJoin`, `Sample` and `Zip` rebind loop locals with
   `let` before closing over them (see squint issue 1).
9. **`Watch`** keys each watch by a unique string and closes over its process
   (see squint issue 3).
10. **Locals named `!`** are renamed (see squint issue 2).
11. **`Propagator` publishers** do not implement `IComparable`.

## Macros on the JVM

`core.cljc` loads on the JVM with its macros only, as sqcr's `core.cljc` does
(since v0.2.0; v0.2.1 makes sqcr's compiler work there): each runtime `def`/`defn` is wrapped in `#?(:squint ...)` (the
JVM can't load the `.cljs` impl namespaces they call), and the `ns` form's
`:clj` branch requires only sqcr's `cr`. squint itself (`:squint`, read by
squint and its SCI) sees the file as before. This is for squint's JVM
compiler, which takes macros as functions in its `:macros` option, e.g. to
compile code using missionary to JS inside a JVM process (`test-jvm/`).
squint 0.16.214 finds an aliased call (`m/sp`) only if `:macros` is also keyed
by the alias; macros sqcr expands inside coroutine bodies (`m/?`) are found by
namespace.

## Changes to the tests

- `(:import missionary.Cancelled)` → `(def Cancelled m/Cancelled)`.
- `(partial instance? X)` → `#(instance? X %)`: `instance?` is not a value.
- Namespaces using `deftask`/`defflow` also require `clojure.test` (squint
  resolves the expanded `clojure.test/deftest` against the calling ns).
- `core_test`: `(evil-keys i)` → `(nth evil-keys i)` (a vector in a var is not
  callable); locals named `!` renamed.
- `lolcat.lib/check` compares set predicates with `=`: squint sets compare
  members by identity, and a set in a local is not callable. `It` is a
  closure. `fn-name` uses `.-name` (no `demunge`).
- `tck/check!` has a `:squint` branch returning a Promise (squint's
  `clojure.test` awaits one; it has no `async` macro), reporting errors with
  `clojure.test/report` (squint's `is` does not catch), and `is`/`if-try`
  expand to nothing/`:default` while SCI loads the namespace.
- **Upstream tck bug:** the ClojureScript branch of `check!` ends its event
  loop with `(when-not (= [] s) ...)`, which returns `nil` once the queue is
  drained, so the state machine is dropped and `done` is called before the
  task or flow completes: on ClojureScript, `deftask`/`defflow` tests pass
  regardless of the outcome. The squint branch returns the continuation, as
  the JVM branch does. Worth reporting upstream.

## Doc examples

`test/de/levering_it/missionary/docs` runs the examples of upstream's `doc/` (tutorials
hello_task, hello_flow, rx_comparison; guides happy_eyeballs,
iterative_queries, retry_backoff), checking the printed output, results and
durations the docs show. The example code is verbatim except where marked
`;; squint:` in the test files:

- Top-level `(m/? task)` blocks, which JS can't do: `(run task)` returns a
  Promise of the outcome (`de.levering-it.missionary.docs.support`); `println`/`prn` record
  the printed lines; `format` is a shim (squint has none).
- JVM-only parts are replaced: `m/via` (unsupported on JS, as upstream's
  ClojureScript; the hello_task execution-model section is reduced to
  checking that), sockets (happy_eyeballs: mock connectors), `UUID`,
  `System/currentTimeMillis`, `java.util.ArrayList`, Java listener `reify`.
- Scaled where the docs' figures would take too long: iterative_queries uses
  1000 items (10000 at 10ms per page of 10 takes 10s+), rx_comparison's merge
  clock runs 50x faster, retry_backoff's give-up case uses a 10ms base.
  retry_backoff's random request fails a given number of times instead.
- squint prints keywords as strings: `(prn :attempt)` prints `"attempt"`.

Two issues in upstream's docs, found by running them:

- **happy_eyeballs:** "If every attempt fails, the whole task fails" — the
  guide's code never terminates then. Each level's staggering branch parks on
  `m/never` after its delay, and `race` fails only when every task failed.
  Reproduced on the JVM with missionary b.48 (`(m/timeout ... 3000
  :TIMED-OUT)` gives `:TIMED-OUT`); the test records this behaviour.
- **rx_comparison, Plug in:** `feed->flow`'s `:err (throw e)` refers to an
  unbound `e` (it doesn't compile on the JVM either); the test throws `v`.

## squint issues

Found while porting (squint 0.16.214), each reproduced in isolation:

1. **Closures in `loop`/`dotimes` share one binding** of the loop locals:
   `(loop [i 0] (.push fs (fn [] i)) (when (< i 2) (recur (inc i))))` gives
   closures all returning `2` (Clojure: `0 1 2`); `dotimes` likewise. Loops
   compile to a JS `while` with a single `let`. Rebinding in the body
   (`(let [i i] ...)`) works around it. Affects user code too.
2. **Calling a local named `!` crashes the compiler**:
   `(defn f [x !] (! x))` fails with "No protocol method IDeref.-deref
   defined for type null"; in another context "Cannot read properties of null
   (reading 'h')".
3. **`add-watch` keys are stringified**: atoms store watches in a plain
   object, so two object keys collide on `"[object Object]"` and the watch fn
   receives the string instead of the key.
4. **Typed `catch` ignores its type; only one `catch` per `try`** (already in
   sqcr's upstream list).
5. **No `IFn` protocol** for deftype/reify; `specify!` is not supported.
6. **Missing:** `iter`, `make-array`, `js-mod`, `demunge`; `instance?` is not
   usable as a value.
7. **`clojure.test/is` does not catch** an exception thrown by its form
   (cljs.test reports it as an error); there is no `async`.
8. **Sets compare members by identity** (`(contains? #{[:a 1]} [:a 1])` is
   `false`), and collections in locals or vars are not callable.
9. **Macro namespaces:** SCI evaluates a macro namespace's runtime
   dependencies (and can't load `defclass` or deftypes with `Object`
   methods); macros `:require-macros`'d by a library namespace are not
   reachable through that namespace's alias.
