# SHIC – Servis elektroniky (PAZ1c)

Desktopová JavaFX aplikácia na evidenciu a správu servisných zákaziek, zariadení, skladu súčiastok a používateľov pre servis elektroniky **SHIC**.

## Požiadavky
- **Java 21** (OpenJDK 21)
- **Maven**
- **Docker** + **Docker Compose**

## Spustenie aplikácie

1. Spustite PostgreSQL databázu (automaticky inicializuje schému a číselníky z `init.sql`):
   ```bash
   docker compose up -d
   ```
2. Spustite JavaFX aplikáciu:
   ```bash
   mvn clean javafx:run
   ```
   Pri prvom štarte nad prázdnou databázou sa automaticky vytvoria 4 demo účty, základné súčiastky a 3 ukážkové zákazky (ich sledovacie kódy sa zobrazia priamo na úvodnej obrazovke).

3. Spustenie unit a integračných testov (vyžaduje bežiaci Docker kvôli Testcontainers):
   ```bash
   mvn test
   ```

## Demo účty (prednaplnené pri prvom štarte)

| Rola | Email | Heslo |
|---|---|---|
| Administrátor | `admin@shic.sk` | `admin123` |
| Prijímací pracovník (Agent) | `agent@shic.sk` | `agent123` |
| Technik | `tech@shic.sk` | `tech123` |
| Zákazník | `customer@shic.sk` | `customer123` |

## Implementované funkcie a technologické črty
- **4 entity + M:N väzba + 3 číselníky:** `User`, `Device`, `Part`, `Order`, väzobná tabuľka `parts_needed` a číselníky `device_types`, `part_types`, `countries` (27 krajín EÚ + možnosť pridať nové položky).
- **PostgreSQL 17 + JdbcTemplate + HikariCP:** relačná databáza v Dockeri s vlastnými PostgreSQL ENUM typmi a connection poolom.
- **DAO + Factory + tenká servisná vrstva:** rozhrania + `Postgres*Dao` aj `Memory*Dao` pre každú entitu, `Factory.INSTANCE`, `UserService` (BCrypt, bez ukladania `password_hash` do entity `User`) a `OrderService` (SHA-256 `tracking_code`, automatický sklad súčiastok a dátumy).
- **Unit a integračné testy:** JUnit 5 testy pre všetky `Memory*Dao`, `Postgres*Dao` (Testcontainers) a oba servisy.
- **JavaFX GUI (11 okien / pohľadov):**
  - verejné sledovanie stavu zákazky bez prihlásenia (`TrackingView`),
  - prihlásenie a registrácia s prepínaním viditeľnosti hesla,
  - prehľad zákaziek podľa 4 rolí s filtrovaním, triedením a farebnými stavmi (`DashboardView`),
  - detail a editácia zákazky so správou súčiastok a výpočtom ceny (`OrderDetailView`),
  - zadanie novej zákazky aj pre walk-in zákazníkov na pobočke (`NewOrderView`),
  - katalóg a sklad súčiastok (`PartsView`), správa používateľov (`UsersView`, `CreateUserView`, `EditUserView`) a profil/nastavenia (`ProfileView`).
- **Viacjazyčnosť (SK / EN):** automatický výber podľa systémového jazyka s fallbackom na angličtinu a živým prepínaním bez reštartu.
- **Dizajn a témy:** vlastný Copper Workshop štýl vo svetlom aj tmavom režime, prispôsobivý layout a vianočný motív v nastaveniach profilu.

## Autori
- Tomáš Vaverčák
- Anton Belica
