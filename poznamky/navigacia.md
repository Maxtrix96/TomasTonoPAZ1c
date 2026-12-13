# Navigácia v projekte SHIC – čo kde hľadať v kóde

Tento súbor je rýchla mapa celého projektu. Keď sa skúšajúci opýta *„Ukážte mi, kde máte X“*, tu okamžite zistíš, ktorý priečinok a súbor otvoriť.

---

## 1. Štruktúra priečinkov projektu

```text
TomasTonoPAZ1c1/
├── docker-compose.yaml          # PostgreSQL 17 kontajner (port 5433, DB shic/shic/shic, auto-init init.sql)
├── init.sql                     # SQL schéma: 3 PG ENUMy, 3 číselníky, 4 entity, parts_needed, FK a úvodné dáta (27 krajín EÚ)
├── pom.xml                      # Maven: Java 21 (release 21), JavaFX 21, Lombok, Ikonli, PostgreSQL, Spring JDBC, HikariCP, jBCrypt, SLF4J/Logback, JUnit 5, Testcontainers
├── README.md                    # Návod na spustenie, demo účty, prehľad funkcií, autori
│
├── src/main/java/sk/upjs/ics/
│   ├── ShicApp.java             # Hlavná JavaFX aplikácia (start, loadMainLayout, DB Alert, stop -> closeDataSource)
│   ├── IDELauncher.java         # Pomocný spúšťač pre IntelliJ (volá ShicApp.main)
│   ├── MainLayoutController.java# Horná lišta, viditeľnosť menu podľa rolí, prepínanie pohľadov/jazyka/témy
│   ├── Factory.java             # Singleton (enum): HikariCP connection pool, JdbcTemplate, tvorba DAO (POSTGRES/IN_MEMORY) a Service
│   ├── DemoDataSeeder.java      # Pri prázdnej DB vloží 4 demo účty, 5 súčiastok, 3 zariadenia a 3 zákazky
│   ├── BadRequestException.java # Vlastná checked výnimka pre neplatný vstup / porušenie biznis pravidla
│   ├── NotFoundException.java   # Vlastná checked výnimka, keď záznam v DB neexistuje
│   ├── UnauthorizedException.java # Vlastná checked výnimka pri zlom prihlásení alebo zmene hesla
│   │
│   ├── devices/                 # Entita Device (record) + DeviceDao + MemoryDeviceDao + PostgresDeviceDao (+ číselník device_types)
│   ├── parts/                   # Entita Part (record) + PartDao + MemoryPartDao + PostgresPartDao (+ číselník part_types)
│   ├── users/                   # Entita User (record bez passwordHash!) + UserDao + Memory/PostgresUserDao (+ countries) + UserService + DefaultUserService
│   ├── orders/                  # Entita Order (record + partsNeeded) + OrderDao + Memory/PostgresOrderDao (LEFT JOIN) + OrderService + DefaultOrderService
│   └── ui/                      # SessionContext + 10 JavaFX kontrolérov (Tracking, Login, Register, Dashboard, OrderDetail, NewOrder, Parts, Users, CreateUser, EditUser, Profile)
│
├── src/main/resources/
│   ├── logback.xml              # Nastavenie logovania: CONSOLE, sk.upjs.ics = INFO, ostatné knižnice = WARN
│   └── sk/upjs/ics/
│       ├── light.css            # Svetlá téma (Copper Workshop)
│       ├── dark.css             # Tmavá téma (Copper Workshop Dark)
│       ├── christmas.css        # Vianočný overlay (načítava sa ako 2. stylesheet)
│       ├── messages_sk.properties # Slovenské preklady GUI a chýb (244 kľúčov)
│       ├── messages_en.properties # Anglické preklady GUI a chýb (244 kľúčov)
│       └── ui/*.fxml            # 11 FXML šablón obrazoviek a modálnych okien
│
└── src/test/java/sk/upjs/ics/
    ├── TestFactory.java         # Singleton (enum): spúšťa PostgreSQL 17 Testcontainer s ./init.sql
    ├── devices/                 # DeviceDaoTest (abstraktný) -> MemoryDeviceDaoTest + PostgresDeviceDaoTest
    ├── parts/                   # PartDaoTest (abstraktný) -> MemoryPartDaoTest + PostgresPartDaoTest
    ├── users/                   # UserDaoTest (abstraktný) -> MemoryUserDaoTest + PostgresUserDaoTest + UserServiceTest
    └── orders/                  # OrderDaoTest (abstraktný) -> MemoryOrderDaoTest + PostgresOrderDaoTest + OrderServiceTest
```

---

## 2. Architektúra – ako tečú dáta v aplikácii

```text
FXML (vzhľad)
   ↓  fx:controller + @FXML
UI Kontrolér (sk.upjs.ics.ui.*)  ←→  SessionContext.INSTANCE (prihlásený user, jazyk, téma)
   ↓  Factory.INSTANCE.get...Service() / get...Dao()
Servisná vrstva (DefaultUserService, DefaultOrderService)
   – biznis pravidlá, BCrypt, SHA-256 tracking kód, odpočet skladu (delta), automatické dátumy, SLF4J logy
   ↓
DAO rozhranie (UserDao, DeviceDao, PartDao, OrderDao)
   ├── Postgres*Dao  → Spring JdbcOperations (JdbcTemplate) → HikariCP → PostgreSQL 17 (Docker)
   └── Memory*Dao    → LinkedHashMap + AtomicLong (rýchle unit testy bez Dockera)
```

**Kedy kontrolér volá Service a kedy priamo DAO?**
* **Service** voláme tam, kde je biznis logika spájajúca viac operácií/tabuliek: registrácia/prihlásenie/zmena hesla/walk-in (`UserService`), vytvorenie zákazky s tracking kódom, priradenie technika, zmena stavu + automatické dátumy, práca so súčiastkami a skladom, výpočet ceny (`OrderService`).
* **DAO** voláme priamo na jednoduché čítanie a priamy CRUD bez medzitabuľkovej logiky (napr. `findAll()`, `findByTrackingCode()`, pridanie položky do číselníka, katalóg súčiastok v `PartsController`, aktivácia/deaktivácia v `UsersController`).

---

## 3. Rýchly vyhľadávač na obhajobu („Kde nájdem...?“)

| Ak sa skúšajúci opýta... | Otvor tento súbor | Ktorá časť / metóda |
|---|---|---|
| **Kde sa spúšťa aplikácia a zatvára DB?** | `ShicApp.java` | `start()`, `loadMainLayout()`, `stop()` |
| **Kde máte Factory a connection pool?** | `Factory.java` | `Factory.INSTANCE`, `getJdbcOperations()` (`HikariDataSource`) |
| **Kde sa prepína Postgres vs. In-Memory?** | `Factory.java` | `DaoType`, `System.getProperty("IN_MEMORY", "false")`, `get*Dao()` |
| **Kde máte definovanú databázu a číselníky?** | `init.sql` | `CREATE TYPE ... AS ENUM`, tabuľky `device_types`, `part_types`, `countries` + `INSERT` 27 krajín EÚ |
| **Kde máte Docker konfiguráciu?** | `docker-compose.yaml` | služba `postgres` (`postgres:17`, port `5433:5432`, mount `./init.sql`) |
| **Ako mapujete M:N vzťah (`orders` ↔ `parts_needed` ↔ `parts`)?** | `PostgresOrderDao.java` | `BASE_SELECT` (`LEFT JOIN`) + `resultSetExtractor` (`LinkedHashMap` cache) |
| **Ako riešite PostgreSQL ENUM v JDBC?** | `PostgresUserDao.java`, `PostgresOrderDao.java` | pretypovanie `?::enum_role`, `?::enum_order_status`, `?::enum_type_of_service` |
| **Ako získavate vygenerované ID po `INSERT`e v PostgreSQL?** | `Postgres*Dao.java` (`create`) | `GeneratedKeyHolder` + `conn.prepareStatement(query, new String[]{"id"})` |
| **Ako riešite číselníky v Jave (Variant B)?** | `DeviceDao`, `PartDao`, `UserDao` | v entite `Long` FK + metódy `findAll*Types()` (`Map<Long, String>`) a `create*Type(String)` |
| **Prečo `User` nemá `passwordHash` a kde je BCrypt?** | `User.java`, `UserDao.java`, `DefaultUserService.java` | `findPasswordHashById()`, `updatePasswordHash()`, `BCrypt.hashpw` / `BCrypt.checkpw` |
| **Kde sa generuje `tracking_code`?** | `DefaultOrderService.java` | `createOrder()` (dočasné UUID → `id` → SHA-256) + `generateTrackingCode()` |
| **Kde sa odpočítavajú a vracajú súčiastky zo skladu?** | `DefaultOrderService.java` | `updateOrderParts()` → `applyPartsUpdate()` (2-fázový prechod cez `delta`), vrátenie pri `CANCELLED` v `updateStatus()` |
| **Kde kontrolujete stavy zákazky a neaktívneho technika?** | `DefaultOrderService.java` | `updateStatus()`, `assignTechnician()`, `isClosedStatus()` |
| **Kde sa dopĺňajú dátumy opravy, odovzdania a splatnosti?** | `DefaultOrderService.java` | `updateStatus()` (`REPAIRED` → `dateOfRepair`, `COMPLETED` → `dateOfCompletion` + `paymentDueDate` +14 dní) |
| **Kde sa validuje walk-in zákazník a normalizácia emailu?** | `DefaultUserService.java` | `createWalkInCustomer()`, `normalizeEmail()`, `isValidEmail()` |
| **Kde sa overuje limit ceny (`DECIMAL(10,2)`)?** | `MemoryPartDao.java`, `MemoryOrderDao.java`, `DefaultOrderService.java` | `MAX_PRICE = 99_999_999.99` + validácie v `PartsController` / `OrderDetailController` |
| **Kde sa rieši logovanie a prečo nelogujete osobné údaje?** | `logback.xml`, `DefaultUserService.java`, `DefaultOrderService.java` | `ConsoleAppender`, `sk.upjs.ics=INFO`, `root=WARN`, v logoch iba `id` / `trackingCode` |
| **Kde sa riešia Testcontainers?** | `TestFactory.java` + `Postgres*DaoTest.java` | `PostgreSQLContainer("postgres:17")` s `MountableFile.forHostPath("./init.sql")` |
| **Ako zdieľate testy medzi `Memory*Dao` a `Postgres*Dao`?** | `UserDaoTest.java` (a ostatné `*DaoTest`) | abstraktná nadtrieda s testami; podtriedy iba v `@BeforeEach` dosadia `Memory*Dao` alebo `Postgres*Dao` |
| **Kde sa prepína jazyk (i18n) bez reštartu?** | `SessionContext.java`, `ShicApp.java`, `MainLayoutController.java` | `Locale.getDefault()` v konštruktore, `ResourceBundle`, `ShicApp.loadMainLayout(activeView)` |
| **Kde sa prepína svetlý / tmavý / vianočný režim?** | `SessionContext.java`, `light.css`, `dark.css`, `christmas.css` | `applyTheme(Scene)` / `applyTheme(Dialog)` mení `getStylesheets()` |
| **Kde sú oprávnenia rolí v GUI?** | `MainLayoutController.java`, `DashboardController.java`, `OrderDetailController.java`, `PartsController.java`, `UsersController.java` | `refreshHeader()`, `configureRoleControls()`, `configurePermissions()`, `canEdit`, `isAdmin` |
| **Kde sa filtrujú a triedia tabuľky?** | `DashboardController.java`, `PartsController.java`, `UsersController.java` | `ObservableList` → `FilteredList` → `SortedList` + číselné `TableColumn` (`Long`, `Integer`, `Double`) |
| **Kde sa generujú demo účty a zákazky?** | `DemoDataSeeder.java` | `seedIfEmpty()` – spustí sa len ak `userDao.findAll().isEmpty()` |

---

## 4. Ďalšie poznámky v tomto priečinku (`poznamky/`)
* **`gui_fxml.md`** – popis všetkých 11 FXML súborov a vysvetlenie všetkých použitých JavaFX prvkov (`VBox`, `FlowPane`, `StackPane`, `Spinner`, `RadioButton`, `%kluc`, `managed`...).
* **`gui_kontrolery.md`** – podrobný prehľad všetkých 11 kontrolérov + `SessionContext` + `ShicApp` (čo volajú, čo validujú a aké práva má každá rola).
* **`logovanie.md`** – vysvetlenie SLF4J vs. Logback, úrovní logovania, `logback.xml`, ochrany osobných údajov (10. prednáška) a zoznam všetkých miest v kóde, kde logujeme.
* **`otazky_a_odpovede.md`** – 20 konkrétnych technických otázok a odpovedí (Docker, Postgres vs. MySQL, HikariCP, Testcontainers, AtomicLong, Lombok `@With`, `LinkedHashMap`, SHA-256, `delta`, regex, `logback.xml`, `Spinner`, `passwordHash` mimo `User`...).
* **`zhrnutia_dni.md`** – chronologický prehľad vývoja projektu po jednotlivých dňoch (Deň 1 – Deň 3).
