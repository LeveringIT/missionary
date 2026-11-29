# missionary for squint

A port of [missionary](https://github.com/leonoel/missionary) — functional
effect and streaming for Clojure/Script — to
[squint](https://github.com/squint-cljs/squint).

Missionary's semantics are kept: the implementation is upstream's
ClojureScript implementation (`src/missionary/impl/*.cljs`, `core.cljc`),
under its own namespace `de.levering-it.missionary` (so it can't clash with
upstream missionary on a classpath or in a bundle),
changed only where squint requires it (see [docs/porting.md](docs/porting.md)),
and it passes upstream's own test suite.

This is not an official missionary project, and it is not affiliated with or
endorsed by missionary's authors.

**Status:** prototype, based on upstream commit `a10f8ca` (2026-11-05,
version `b.48`), tested with squint 0.14.210 to 0.16.214, sqcr 0.2.1 and
Node 22 and 24.

## Installation

Add the port to the `:deps` of your project's `squint.edn`, pinned to a
commit:

```clojure
{:paths ["src"]
 :deps {io.github.HendrikLevering/missionary-squint
        {:git/url "https://github.com/HendrikLevering/missionary-squint.git"
         :git/sha "<commit>"}}}
```

It needs squint 0.14.210 or newer and the `clojure` CLI, git and Java on the `PATH`.

## Usage

```clojure
(ns app
  (:require [de.levering-it.missionary.core :as m]))

(def task
  (m/sp (let [x (m/? (m/sleep 100 1))]
          (+ x (m/? (m/sleep 100 2))))))

(task #(prn :success %) #(prn :failure %))   ;; prints :success 3 after 200ms
```

As on ClojureScript, `m/?` outside of `sp`/`ap` is unsupported (no blocking).

The API is missionary's (`sp`, `ap`, `cp`, `?`, `?>`, `?<`, `amb`, `amb=`,
`join`, `race`, `reduce`, `eduction`, `latest`, `sample`, `zip`,
`group-by`, `relieve`, `buffer`, `watch`, `observe`, `dfv`, `mbx`, `rdv`,
`sem`, `holding`, `memo`, `stream`, `signal`, `store`, ...). As in
upstream's ClojureScript build, `via`, `via-call`, `publisher` and
`subscribe` are not supported.

## Compiling inside a JVM process

squint's compiler also runs as a JVM library (`squint.compiler/compile-string`),
e.g. to compile client code on the server, without Node or the squint CLI.
The port's macros load on the JVM (macros only), so they can be given to it
as its `:macros` option, with `:resolve-ns` pointing imports at the port's
runtime JS (compiled once with squint). `squint-opts` in
[test-jvm/…/jvm_compile_test.clj](test-jvm/de/levering_it/missionary/jvm_compile_test.clj)
builds both. squint 0.16.214 looks an aliased call such as `m/sp` up by the
alias, so the macros are given under each alias the code uses too.

## Differences from missionary on ClojureScript

- **Namespaces** are `de.levering-it.missionary.*`: require
  `de.levering-it.missionary.core` instead of `missionary.core`. Auto-resolved
  keywords follow (`race`'s failure data is under
  `:de.levering-it.missionary.core/errors`, i.e. `::m/errors`).
- **`m/Cancelled`** instead of `(:import missionary.Cancelled)`:
  `(instance? m/Cancelled e)`.
- **A typed `catch` catches everything** (squint): `(catch m/Cancelled e ...)`
  also catches other errors, and a `try` accepts only one `catch`. Test the
  type yourself:

  ```clojure
  (try (m/? task)
       (catch :default e
         (if (instance? m/Cancelled e) :cancelled (throw e))))
  ```

- **In `sp`/`ap`/`cp` bodies** (sqcr): a `?`, `?>` or `?<` inside `doseq` or
  `for` is a compile error (use `loop`/`recur`, `dotimes` or `while`); a
  `set!` of a local is a compile error; use `(get m k)` rather than calling a
  map, set or keyword held in a local.
- **Maps, sets and keywords as functions** work where missionary takes a
  function (`(m/reductions {} 0 flow)`, `(m/group-by :k flow)`, the default
  semigroup `{}` of `relieve` and `signal`, `join`/`latest`/`sample`/`zip`
  combinators).
- **Writing a flow or task by hand:** a task is `(fn [s f] cancel-thunk)`, as
  in missionary. A flow iterator must be callable (cancel) and derefable
  (transfer); squint has no `IFn`, so `(reify IFn IDeref ...)` is not
  possible. Use a function carrying squint's `IDeref` implementation, as
  `de.levering-it.missionary.impl.Util/iterator` does.
- Publishers (`memo`, `stream`, `signal`) are not `compare`-able (upstream
  implements `IComparable` on them).
- `m/Cancelled` is, as upstream's ClojureScript `missionary.Cancelled`, a plain
  constructor with a `message`, not an `Error` subclass.

Squint itself also differs from ClojureScript in ways that matter for code
written with missionary: closures created in a `loop`/`dotimes` body share
one binding of the loop locals (rebind with `let`), and atom watch keys are
stringified. See [docs/porting.md](docs/porting.md#squint-issues).

## Tests

Needs the `clojure` CLI: `squint.edn` takes the port and sqcr from `deps.edn`,
as a user's project does.

```sh
npm install
npm test            # fast: upstream's test suite and timed scenarios (~3s)
npm run test:slow   # slow: missionary's guides and tutorials (~20s)
npm run test:jvm    # compiling inside the JVM (~15s)
npm run test:all    # all three
```

- **Fast** (`test/runner.cljs`): upstream's test suite
  (`test/de/levering_it/missionary/*_test.cljc`, 185 tests, with the lolcat and tck
  harnesses; upstream's JVM-only `pub_test`/`sub_test` are not included) and
  `test/de/levering_it/missionary/timed_scenarios.cljs`.
- **Slow** (`test/slow_runner.cljs`): the examples of missionary's `doc/`
  guides and tutorials (`test/de/levering_it/missionary/docs`, 49 tests), which keep the
  docs' delays.

- **JVM** (`test-jvm/`): code using the port compiled with squint's JVM
  compiler inside the JVM; Node runs the compiled code to check its output.

## License

Copyright (c) 2026 Levering IT GmbH, for the port's own changes and additions.

Distributed under the [Eclipse Public License 2.0](LICENSE). Contains code derived from missionary (by Léo Noel and
contributors).
