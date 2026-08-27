# Upgrade Readiness Assessment

**Application:** Spring Framework PetClinic (`org.springframework.samples:spring-framework-petclinic:5.3.22`)
**Repository:** `liorbelhassen/lab`, commit `030c1ec` ("Legacy Spring MVC application running on Java 8")
**Assessed:** 2026-08-27
**Target:** Java 17 + modern framework stack (read here as Spring Boot 3.x / Spring Framework 6.x, Hibernate 6.x, Jakarta EE 9+)

## Verdict up front

This is a **small, clean, well-tested application with an old-fashioned deployment model**. There is no
mystery code, no reflection-heavy magic, no home-grown framework, and no dead branches. Nearly all of the
work is *mechanical namespace and dependency migration* plus **one genuine rewrite decision: the JSP view
layer**, which is also the part with the weakest test protection.

Size: 47 main Java files / 3,129 LOC, 11 test files / 905 LOC, 9 JSPs + 10 JSP tag files / 622 lines,
485 lines of SQL across 4 database dialects, 6 Spring XML config files.

Estimate: **11–16 engineer-days** for a Spring Framework 6 / Tomcat 10 lift keeping JSP;
**19–27 engineer-days** for the full Spring Boot 3 + Thymeleaf modernization. Assumptions in the last section.

Two facts worth knowing before planning, both verified in this environment:

1. **The build already passes on JDK 17.** `./mvnw clean package` succeeds and all **62 tests pass** under
   Temurin 17.0.20.1. The code is compiled with `source/target 1.8`, so this proves *toolchain* readiness,
   not runtime readiness — the artifact is still a Servlet 4 (`javax.*`) WAR.
2. **CI is almost certainly not running.** `.github/workflows/maven-build.yml` triggers on `push`/`pull_request`
   to `master`, but the default branch is `main`. Whatever green badge the README shows comes from upstream,
   not from this repo. The migration will need CI stood up on day 1, before anything else.

---

## 1. Current versions

| Layer | Current | Target implication |
|---|---|---|
| Java language/bytecode | 1.8 (`maven.compiler.source/target=1.8`) | 17 |
| JDK available in build env | Temurin 17 (build verified green) | no change needed |
| Build tool | Maven, wrapper pinned to **3.5.4** (`.mvn/wrapper/maven-wrapper.properties`, Takari wrapper 0.5.4) | Maven 3.9.x + official wrapper |
| Packaging | WAR (`finalName=petclinic`), no `web.xml` — programmatic `PetclinicInitializer` | Boot WAR or executable JAR |
| Web framework | **Spring Framework 5.3.22** (spring-webmvc, spring-jdbc, spring-oxm, spring-context-support), XML bean config | Spring Framework 6.1.x / Boot 3.x |
| View technology | **JSP + JSTL** (`taglibs-standard-jstlel` 1.2.5), 10 custom `.tag` files, Spring form tags | jakarta JSTL 3.0, or Thymeleaf rewrite |
| ORM | **Hibernate 5.6.11.Final** via `hibernate-entitymanager` (deprecated shim artifact) | Hibernate 6.4+ (`hibernate-core`) |
| Data access | Three interchangeable repository implementations selected by Spring profile: `jdbc`, `jpa`, `spring-data-jpa` | unchanged, but 3× the migration surface |
| Spring Data | BOM **2021.1.0-RC1** — a *release candidate*, pulled from `repo.spring.io/milestone` | managed by Boot BOM |
| Bean Validation | `javax.validation` + Hibernate Validator 6.2.0 | `jakarta.validation` + HV 8.x |
| Servlet API | `tomcat-servlet-api` 9.0.46 (Servlet 4.0, `javax.servlet`) | Tomcat 10.1 (Servlet 6.0, `jakarta.servlet`) |
| Connection pool | `tomcat-jdbc` 9.0.46 (`org.apache.tomcat.jdbc.pool.DataSource`) | HikariCP (Boot default) |
| Caching | **EhCache 2** — Spring `EhCacheCacheManager` + `hibernate-ehcache`, `src/main/resources/cache/ehcache.xml` | Caffeine or JCache/Ehcache 3 |
| AOP / monitoring | AspectJ 1.9.7, `CallMonitoringAspect` exported over JMX (`context:mbean-export`) | AspectJ 1.9.21+, Micrometer if JMX is dropped |
| XML marshalling | `spring-oxm` + `javax.xml.bind` JAXB API 2.3.1 / runtime 2.3.4 (`Vets`, `MarshallingView`) | `jakarta.xml.bind` 4.x + JAXB runtime 4.x |
| JSON | Jackson 2.12.4 | 2.15+ (Boot-managed) |
| Logging | SLF4J 1.7.32 + Logback 1.2.6 | SLF4J 2.x + Logback 1.4.x |
| Databases | H2 2.1.214 (default), HSQLDB 2.5.2, MySQL `mysql-connector-java` 8.0.28, PostgreSQL 42.5.0 | `com.mysql:mysql-connector-j` |
| Asset pipeline | **WRO4J 1.8.0** maven plugin compiling Bootstrap 3.3.6 LESS → CSS at `generate-resources` | replace or pre-build CSS |
| Front-end libs | WebJars: Bootstrap 3.3.6, jQuery 3.5.1, jQuery-UI 1.12.1 | Bootstrap 5 if views are rewritten |
| Local run | `jetty-maven-plugin` 9.4.43 (`jetty:run-war`), `WEB-INF/jetty-web.xml` classloader hack | Boot devtools / Jetty 12 |
| Container image | `jib-maven-plugin` 2.6.0, no explicit base image (defaults to a Jetty 9/Java 8 base for WARs) | explicit JDK 17 base |
| Tests | JUnit Jupiter 5.8.1, Mockito 4.0.0, AssertJ 3.21.0, Hamcrest 2.2, Spring Test MockMvc; JaCoCo 0.8.6 | JUnit 5.10, Mockito 5.x (Mockito 4 is not JDK 17-friendly for inline mocking) |

---

## 2. Blockers, in the order they will surface

Ordered by when a team actually hits them: build → compile → context startup → runtime → deployment.

### B1. No working CI, and CI is the migration's only safety net — **small**
*Why it blocks:* `.github/workflows/maven-build.yml` listens on `master` while the branch is `main`, so no
build or test currently runs on change. A namespace migration without a green/red signal per commit is
guesswork.
*Effort:* small — fix the trigger, drop the Java 8/11 matrix legs, add a JDK 17 leg. Under a day.

### B2. Maven wrapper pinned to 3.5.4 (2018) with the retired Takari wrapper — **small**
*Why it blocks:* Maven 3.5.4 predates JDK 9 module encapsulation handling and is unsupported by current
plugin versions; Boot 3 / recent compiler and surefire plugins expect Maven 3.6.3+. It happens to run here,
but it will fail as soon as plugin versions move.
*Effort:* small — regenerate the wrapper at 3.9.x. Hours.

### B3. `javax.*` → `jakarta.*` namespace migration — **medium**
*Why it blocks:* Spring 6 / Hibernate 6 / Tomcat 10 only bind to `jakarta.*`. Nothing compiles until the whole
graph moves together. Surface: **22 files** with `javax` imports — 46 `javax.persistence`, 9 `javax.validation`,
3 `javax.xml.bind`, 3 `javax.sql`, 2 `javax.servlet` — plus the JSTL taglib URIs in the JSPs
(`http://java.sun.com/jsp/jstl/*` → `jakarta.tags.*`).
*Effort:* medium — individually trivial and largely automatable (OpenRewrite `UpgradeToJava17` +
`JavaxToJakarta`), but it touches nearly half the codebase at once and cannot be landed incrementally.

### B4. Hibernate 5.6 → 6.x, including two artifacts that no longer exist — **medium**
*Why it blocks:* `hibernate-entitymanager` was folded into `hibernate-core` and `hibernate-ehcache` was
dropped; neither resolves for Hibernate 6, so the POM fails to build. Beyond coordinates, Hibernate 6 changes
dialect resolution (the `HibernateJpaVendorAdapter p:database="${jpa.database}"` wiring in
`business-config.xml` is Spring-side and survives, but per-dialect behaviour shifts), tightens HQL/Criteria,
and changes default `IDENTITY`/sequence handling — relevant because all 4 schemas use identity columns.
*Effort:* medium — the entity model is 11 simple classes with no inheritance tricks beyond
`BaseEntity`/`NamedEntity`, but the SQL/dialect fallout needs per-database verification.

### B5. EhCache 2 caching support removed — **small/medium**
*Why it blocks:* Spring Framework 6 removed `org.springframework.cache.ehcache.*` (`EhCacheCacheManager`,
`EhCacheManagerFactoryBean`), which `tools-config.xml` wires directly, and EhCache 2's `ehcache.xml` schema
is not Ehcache 3. The `@Cacheable("vets")` path breaks at context startup, not at compile time.
*Effort:* small/medium — one cache with a 60s TTL; swapping to Caffeine is a few lines. Only medium if
someone insists on Ehcache 3 + JCache and its XML.

### B6. XML bean configuration + WAR bootstrap → Boot auto-configuration — **medium (large if done in one step)**
*Why it blocks:* Not strictly a blocker — Spring 6 still reads XML — but "modern framework stack" implies Boot.
The app boots through `PetclinicInitializer extends AbstractDispatcherServletInitializer` and 6 XML files
(`business-config`, `datasource-config`, `mvc-core-config`, `mvc-view-config`, `tools-config`,
`data-access.properties`), with `<beans profile="...">` blocks selecting the persistence strategy and a
`<jdbc:initialize-database>` bootstrapping schema+data. Boot replaces all of it (`spring.sql.init.*`,
`spring.datasource.*`, `@Profile` config classes), and DB settings currently arrive via **Maven resource
filtering** of `data-access.properties` (`${jdbc.url}` etc. are baked in at build time by the H2/HSQLDB/MySQL/
PostgreSQL profiles) — that build-time coupling must become runtime configuration.
*Effort:* medium as a staged move (Spring 6 XML first, Boot second); large if combined with B7 in one PR.

### B7. JSP view layer — **medium effort, highest risk**
*Why it blocks:* Spring Boot 3 supports JSP only for WAR deployment to an external container, and never for
executable JARs; JSTL moves to `jakarta.tags.*` with new taglib URIs and a new `jakarta.servlet.jsp.jstl`
implementation. So the team must choose: (a) stay a WAR on Tomcat 10.1 and re-point 19 view files at jakarta
JSTL — cheap, keeps the legacy deployment model; or (b) rewrite 9 JSPs + 10 `.tag` files (622 lines,
including `layout.tag`, `inputField.tag`, `selectField.tag`, `menu.tag`) into Thymeleaf — which is what
"modern stack" normally means, and is the only path to an executable JAR.
*Effort:* medium (2–4 days of rewriting for (b), well under a day for (a)) — but see §3: **zero tests render
these views**, so the cost is in manual verification, not in typing.

### B8. Servlet container and deployment chain — **medium**
*Why it blocks:* `tomcat-servlet-api` 9 / `jetty-maven-plugin` 9.4 / `WEB-INF/jetty-web.xml` /
`jib-maven-plugin` 2.6.0 with an implicit Jetty-on-Java-8 base image are all `javax.servlet`-era. A
`jakarta.servlet` WAR will not deploy to Tomcat 9 or Jetty 9 at all — this is a hard runtime wall, and it
also breaks the local dev loop (`./mvnw jetty:run-war` from the README) and the published Docker image.
*Effort:* medium — mostly configuration, but it touches how everyone runs and ships the app, so it needs
coordination with whoever owns the deployment target. The `jetty-web.xml` `parentLoaderPriority` hack exists
to work around a `tomcat-jdbc`/Jetty classloader conflict; it should disappear with HikariCP.

### B9. Spring Data BOM pinned to a release candidate from a milestone repo — **small**
*Why it blocks:* `spring-data-bom:2021.1.0-RC1` plus a `repo.spring.io/milestone` repository declaration is a
non-reproducible, unsupported baseline (milestone artifacts are subject to removal). Any credible upgrade
starts by getting onto a GA BOM.
*Effort:* small — deleting the BOM import and the milestone repo in favour of the Boot 3 parent. Hours,
and it *reduces* risk immediately.

### B10. Test-stack modernization — **small**
*Why it blocks:* Mockito 4.0.0 predates official JDK 17 support and its inline mock maker is noisy on modern
JVMs; the tests also use quirks that a Boot migration should clean up — `mvc-test-config.xml` builds mocks
through `<bean class="org.mockito.Mockito" factory-method="mock">`, `ClinicServiceJdbcTests` still imports
`SpringJUnit4ClassRunner`, and surefire only includes `**/*Tests.java` (any file named `*Test.java` is
silently skipped). None of this blocks compilation; it blocks trusting the suite.
*Effort:* small — version bumps plus `@MockBean`/`@MockitoBean` wiring. About a day.

### B11. Peripheral dependency churn — **small (each)**
*Why it blocks:* individually minor, collectively a half-day of yak-shaving: `javax.xml.bind`/`jaxb-runtime`
2.3 → 4.x for `Vets` + `MarshallingView`; `mysql-connector-java` → `com.mysql:mysql-connector-j`; SLF4J 2 /
Logback 1.4 (binding mechanism changed); AspectJ 1.9.7 → 1.9.21+ to weave Java 17 bytecode; Jackson 2.15.
*Effort:* small.

### B12. WRO4J LESS pipeline — **small/medium**
*Why it blocks:* `wro4j-maven-plugin` 1.8.0 is effectively unmaintained; the POM already carries a
`mockito-core` dependency inside the plugin declaration purely as a "required for Java 9 and above" hack, and
a comment warns about version/Java coupling. It runs today on JDK 17 (verified), so it is not an immediate
wall — but it is a dead-end tool compiling Bootstrap 3 LESS, and if the views are rewritten (B7) it should
be deleted rather than upgraded.
*Effort:* small if deleted with pre-built CSS or Bootstrap 5 WebJars; medium if the LESS customization in
`src/main/webapp/resources/less/petclinic.less` must be preserved byte-for-byte.

---

## 3. Where the risk concentrates

Risk here means "a change that compiles and starts, but behaves differently, and nothing tells you".

1. **The view layer — the single riskiest area.** 9 JSPs and 10 tag files, and **not one test renders any of
   them**. Every controller test asserts view *names* and model attributes via
   `MockMvcBuilders.standaloneSetup(...)`; `ValidatorTests` covers bean validation, not markup. A JSTL
   re-point or a Thymeleaf rewrite can therefore break form binding, date formatting (`localDate.tag`),
   validation-error display, or navigation with a fully green build. This is also where user-visible
   regressions are most expensive.
2. **The JDBC repository implementation.** ~28 hand-written SQL statements across four
   `Jdbc*RepositoryImpl` classes, plus `JdbcPetVisitExtractor` / `OneToManyResultSetExtractor` — custom
   `ResultSetExtractor` logic that manually stitches a one-to-many join and depends on row ordering and
   `ResultSet` metadata behaviour. Coverage is good (94% instruction) but only ever against **H2**. Driver and
   dialect upgrades change type coercion and generated-key retrieval (`SimpleJdbcInsert`), and MySQL/
   PostgreSQL behaviour is unverified by any automated test.
3. **The three-way persistence profile matrix.** `jdbc` × `jpa` × `spring-data-jpa` against 4 dialects is 12
   runtime combinations; tests exercise 3 of them, all on H2. Whatever the production profile is, the
   migration must not silently regress the other two — and if only one is actually used in production, the
   cheapest risk reduction available is **deleting the other two implementations before migrating** (roughly
   a third of the main source tree).
4. **Application bootstrap and configuration.** `PetclinicInitializer` has **0% coverage**, and the
   build-time property filtering means a mis-set Maven profile produces a WAR that points at the wrong
   database with no test able to notice. Boot migration rewrites exactly this code path.
5. **Caching + AOP + JMX.** `CallMonitoringAspect` is at **0% coverage** and is wired through
   `aop:aspectj-autoproxy` + `context:mbean-export`; the `vets` cache has a 60-second TTL. If any external
   dashboard consumes the `petclinic:type=CallMonitor` MBean, that contract is invisible from inside the repo
   and will break silently when the aspect or cache manager is swapped.
6. **Externally visible contracts on `/vets.json` and `/vets.xml`.** These are explicit `@GetMapping`s with
   dots in the path, backed by `spring-oxm` JAXB and a `vets/vetList.xml` `MarshallingView` bean in
   `mvc-view-config.xml` that appears vestigial now that the controller uses `@ResponseBody`. Spring 6's
   `PathPatternParser` and the removal of path-extension content negotiation make this area worth explicit
   re-testing; I would treat "does any external consumer call these?" as an open question for the business,
   not a code question.

---

## 4. Test coverage available to protect the migration

**Measured, not estimated** — JaCoCo 0.8.6 report from `./mvnw package` on JDK 17 (62 tests, all passing):

| Package | Instruction | Branch |
|---|---|---|
| `repository.jpa` | 95.9% | 83.3% |
| `web` (controllers, validator, formatter) | 94.9% | 79.4% |
| `repository.jdbc` | 94.1% | 78.3% |
| `service` | 100% | 0% (no branches) |
| `model` | 77.8% | 61.1% |
| `util` | 19.6% | 40.0% |
| `petclinic` (bootstrap) | 0% | 0% |
| **Total** | **84.4%** | **72.8%** |

What exists, and what it actually proves:

- `AbstractClinicServiceTests` — 11 real integration tests (Spring context + H2 + schema/data SQL), run three
  times via `ClinicServiceJdbcTests`, `ClinicServiceJpaTests`, `ClinicServiceSpringDataJpaTests` (33 of the 62
  tests). **This is the migration's strongest asset**: it exercises all three persistence strategies end-to-end
  through the service facade and will catch most Hibernate 6 / JPA regressions.
- Controller tests (28 tests) — MockMvc against mocked `ClinicService`, asserting status, model attributes,
  view names, and JSON/XML payloads for `/vets.*`. Good for routing, binding, and validation wiring.
- `ValidatorTests` (1 test) — Bean Validation smoke test; will confirm the HV 6 → 8 move.

Where it is thin — in the order it will hurt:

1. **No view rendering at all.** No JSP compilation test, no full-container test, no browser/E2E test. Nothing
   protects B7, the riskiest change. A JMeter plan exists (`src/test/jmeter/petclinic_test_plan.jmx`) but is
   not wired into the build.
2. **Only H2 is ever exercised.** The MySQL and PostgreSQL `schema.sql`/`data.sql` (and the PostgreSQL schema
   is materially different, 84 vs 64 lines) have no automated verification. Testcontainers coverage should be
   treated as *part of the migration cost*, not a nice-to-have.
3. **Zero coverage on bootstrap (`PetclinicInitializer`) and on `CallMonitoringAspect`** — precisely the two
   things a Boot migration rewrites.
4. **No CI executing any of it** (B1). Coverage on paper, not in the pipeline.
5. **Surefire includes only `**/*Tests.java`**, so any new test named `*Test.java` will be silently ignored —
   a trap for the migration team.
6. **`model` branch coverage 61%** — mostly `Owner.getPet(...)`'s case-insensitive lookup and the
   `PropertyComparator` sorting, which is the kind of collection/ordering logic Hibernate 6 fetch changes can
   perturb.

**Recommendation:** spend the first 2–3 days *before* touching any framework version on (a) fixing CI, (b)
adding a Testcontainers run of `AbstractClinicServiceTests` against MySQL and PostgreSQL, and (c) adding ~8
happy-path HTTP smoke tests that render the real views in a real container. That work is not throwaway and it
converts the riskiest blocker (B7) from "hope" into "red build".

---

## 5. Effort estimate

Two credible destinations. Pick one deliberately — the difference is roughly 8–11 days.

### Path A — "Lift": Java 17 + Spring Framework 6.1 + Hibernate 6, still a WAR on Tomcat 10.1, keep JSP and XML config

| Work | Days |
|---|---|
| CI + wrapper + GA dependency baseline (B1, B2, B9) | 1.0–1.5 |
| Test hardening before migration (Testcontainers, container smoke tests) | 2.0–3.0 |
| `javax` → `jakarta` across 22 Java files + 19 view files (B3) | 1.5–2.5 |
| Hibernate 6 + artifact/dialect fallout, verified on 4 dialects (B4) | 2.0–3.0 |
| EhCache 2 → Caffeine (B5) | 0.5–1.0 |
| Tomcat 10.1 / Jetty 12 / Jib base image / local dev loop (B8) | 1.5–2.5 |
| Peripheral deps + test stack (B10, B11) | 1.0–1.5 |
| Manual UI regression pass over the 9 JSP screens | 1.0 |
| **Total** | **11–16 days** |

### Path B — "Modernize": Path A plus Spring Boot 3.x, Thymeleaf, HikariCP, externalized config, WRO4J removed

| Additional work on top of Path A | Days |
|---|---|
| Boot 3 parent, auto-configuration, `@Profile` config classes replacing 6 XML files, `spring.sql.init` (B6) | 3.0–4.5 |
| JSP + 10 tag files → Thymeleaf, 9 templates + fragments (B7) | 2.5–4.0 |
| Drop WRO4J; Bootstrap 5 WebJars or pre-built CSS (B12) | 0.5–1.5 |
| Extra UI regression + accessibility/visual diff pass (views were rewritten, not re-pointed) | 1.5–2.0 |
| **Total (Path A + above)** | **19–27 days** |

### Assumptions

- **One engineer**, comfortable with Spring but not necessarily with this codebase, working without parallel
  feature delivery on the same files. Two engineers do not halve this — B3 is a single atomic change.
- Estimates cover **code, tests, and local verification through to a green build and a manually verified UI**.
  They exclude: production deployment/rollout, performance or load testing, security review, infrastructure
  changes (container platform, JVM rollout, DB upgrades), and stakeholder coordination.
- **All three persistence profiles are kept.** If the organization confirms only one is used, subtract
  **2–3 days** from either path and remove a large slice of §3 risk.
- OpenRewrite recipes are used for the namespace and Boot migrations, with hand review. Doing B3 by hand adds
  ~1 day and materially raises the odds of a missed import.
- No Java 17 language modernization (records, sealed types, pattern matching), no architectural change, no new
  features. The app stays a 3-layer PetClinic.
- Bootstrap 3 → 5 in Path B is a *styling* migration only; if the team wants a redesign, that is a separate
  piece of work and not costed here.
- The 62 existing tests continue to be treated as the definition of correct behaviour. If they encode current
  bugs, this plan preserves them.
- Add **20–30%** to whichever total if this application is the *first* of the fleet: the first migration pays
  for recipe development, CI patterns, and base-image work that later applications reuse. Conversely, if the
  fleet shares this exact shape (Spring Framework PetClinic-style WAR, XML config, JSP), later applications
  should land nearer the low end.

---

## 6. What I could not assess

I built and tested the application on JDK 17 in this environment (`./mvnw clean package`, 62/62 tests green),
so the claims about the build, the test suite, and coverage are measured. The following are **not** verified
and should not be planned as known:

- **Runtime behaviour on a Servlet 6 container.** Nothing here has been deployed to Tomcat 10.1 or Jetty 12;
  classloading, JSP compilation with jakarta JSTL, and the `tomcat-jdbc`/pool interaction are inferences from
  the dependency graph, not observations.
- **MySQL and PostgreSQL correctness.** No MySQL or PostgreSQL server was available; those `schema.sql`/
  `data.sql` scripts and drivers are untested here and by the suite. Dialect surprises are the most likely
  source of estimate overrun in B4.
- **Which persistence profile and which database production actually uses.** `PetclinicInitializer` defaults
  to `jpa` and the POM defaults to H2, neither of which is plausible for production. This single answer moves
  the estimate by 2–3 days and reshapes the risk section.
- **Whether `/vets.json` and `/vets.xml` have external consumers**, and whether anything monitors the
  `petclinic:type=CallMonitor` JMX MBean. Both are contracts invisible from the repository.
- **Deployment topology and constraints** — app server ownership, JVM availability, whether an executable JAR
  is even acceptable in the target environment. This decides Path A vs Path B more than any technical factor
  in this document.
- **Hibernate 6 query fallout in detail.** The Spring Data derived queries and the two JPQL/Criteria usages
  look benign, but I did not compile against Hibernate 6; confirming that requires actually running the
  migrated build.
- **Visual fidelity of the LESS-compiled CSS** if WRO4J is removed. `petclinic.less` customizes Bootstrap 3
  variables; how much of that survives a Bootstrap 5 move is a design question, not a build question.
