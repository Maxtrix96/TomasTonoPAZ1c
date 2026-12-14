# GUI – Kontroléry, oprávnenia a validácie (SHIC)

Tento prehľad slúži ako rýchla mapa na obhajobu: **čo ktorý kontrolér robí, ktoré DAO/Servisy volá a kde presne sa kontrolujú oprávnenia a vstupy**.

---

## 1. Jadro GUI (spustenie, stav sedenia a hlavný rám)

### `ShicApp.java` (`sk.upjs.ics`)
* **Úloha:** Vstupný bod JavaFX aplikácie (`extends Application`).
* **Čo robí:**
  * `start(Stage)`: zaregistruje globálny `UncaughtExceptionHandler` na JavaFX vlákne (`handleUncaughtUiException` – ak počas behu aplikácie spadne Docker/PostgreSQL, zachytí `DataAccessException`/`SQLException`, zaloguje chybu a zobrazí lokalizovaný `Alert` namiesto tichého pádu; po reštarte Dockera aplikácia pokračuje ďalej). Potom zavolá `DemoDataSeeder.seedIfEmpty()`. Ak sa nepodarí pripojiť k PostgreSQL už pri štarte, zobrazí lokalizovaný JavaFX `Alert`. Nastaví `minWidth=860, minHeight=580` a načíta `tracking`.
  * `loadMainLayout(String initialView)`: načíta `ShicApp.fxml` s aktuálnym `ResourceBundle` zo `SessionContext` a aplikuje CSS tému — **takto funguje zmena jazyka bez reštartu celej aplikácie** (vymení sa `scene.setRoot(rootPane)`).
  * `stop()`: zavolá `Factory.INSTANCE.closeDataSource()`, čím korektne zatvorí `HikariCP` connection pool.

### `SessionContext.java` (`sk.upjs.ics.ui`)
* **Úloha:** Singleton (`enum`), ktorý drží stav aktuálneho UI sedenia.
* **Čo drží:** `currentUser`, `locale` + `bundle` (pri štarte automaticky vyberie SK ak systémový jazyk začína na `"sk"`, inak EN), `theme` (`LIGHT`/`DARK`), `stylePack` (`CLASSIC`/`CHRISTMAS`), `lastTrackedCode` (aby sa pri zmene jazyka nezavrel výsledok sledovania).
* **Kľúčové metódy:**
  * `logout()`: vynuluje `currentUser` aj `lastTrackedCode`.
  * `canManageAllLookups()`: `true` iba pre `ADMIN` (pridávanie do `countries`).
  * `canManageTechnicalLookups()`: `true` pre `ADMIN` a `TECHNICIAN` (pridávanie do `device_types`, `part_types` a editácia skladu).
  * `translateError(Exception)`: prekladá anglické hlášky výnimiek zo servisov/DAO (`BadRequestException`, `UnauthorizedException`) do SK/EN.
  * `formatCustomerDisplay(User)` / `formatAddress(User)`: formátuje zákazníka s `#ID`, kontaktom a adresou (rozlíšenie menovcov).
  * `applyTheme(Scene)` / `applyTheme(Dialog<?>)`: prepína `light.css` / `dark.css` a voliteľne pripojí druhý stylesheet `christmas.css`.

### `MainLayoutController.java` (`sk.upjs.ics`)
* **Úloha:** Ovláda hornú navigačnú lištu a prepínanie obrazoviek v `contentContainer`.
* **Kde sa kontroluje viditeľnosť menu podľa rolí (`refreshHeader()`):**
  * `Prehľad zákaziek` a `Profil`: všetci prihlásení.
  * `Nová zákazka`: všetci prihlásení **okrem `TECHNICIAN`** (technik zákazky len opravuje).
  * `Súčiastky`: `ADMIN`, `TECHNICIAN`, `CUSTOMER_SERVICE_AGENT` (`CUSTOMER` sklad nevidí).
  * `Používatelia`: `ADMIN` a `CUSTOMER_SERVICE_AGENT`.
* **Ďalšie akcie:** otvára modálne okná `LoginView` a `RegisterView`, rieši `onLogoutClicked()`, `onToggleLanguageClicked()` (volá `ShicApp.loadMainLayout(activeView)`) a `onToggleThemeClicked()` (okrem prepnutia CSS zosynchronizuje aj `ProfileController.syncThemeSelection()`, ak je práve otvorený profil).

---

## 2. Kontroléry jednotlivých obrazoviek (`sk.upjs.ics.ui`)

### 1. `TrackingController.java` (*Sledovanie zákazky*)
* **Volá:** `OrderDao.findAll()` (na 3 ukážkové kódy), `OrderDao.findByTrackingCode(code)`, `DeviceDao.findById(...)`, `DeviceDao.findAllDeviceTypes()`.
* **Čo kontroluje:**
  * Prázdny vstup → `tracking.enterCode`; neexistujúci kód → `NotFoundException` → `tracking.notFound`.
  * Skrýva `ctaCard`, ak je používateľ prihlásený.
  * Pri prepnutí jazyka v `initialize()` znova načíta `SessionContext.getLastTrackedCode()`, aby ostala karta výsledku otvorená.
  * V `displayOrder(...)` nastavuje farebnú CSS triedu stavového badge cez `SessionContext.statusCssClass(...)`.

### 2. `LoginController.java` (*Prihlásenie – modál*)
* **Volá:** `UserService.authenticate(email, password)`.
* **Čo kontroluje:**
  * Prázdny email alebo heslo → `login.errorEmpty`.
  * Zlé heslo, neznámy email alebo neaktívny/walk-in účet → `UnauthorizedException` → jednotná hláška `login.errorInvalid` (útočník nezistí, či email existuje).
  * Oko pri hesle: `visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty())` – obojsmerné prepojenie z 3. prednášky.

### 3. `RegisterController.java` (*Registrácia zákazníka – modál*)
* **Volá:** `UserDao.findAllCountries()`, `UserService.register(newUser, password)`.
* **Čo kontroluje:**
  * Zhodu hesla a potvrdenia (`password.equals(confirm)`).
  * Všetky povinné polia (`*`) okrem telefónu; predvyberie Slovensko v `countryComboBox`.
  * Vždy vytvára účet s rolou `User.Role.CUSTOMER` (zákazník si nemôže zvoliť inú rolu).
  * Zvyšok (validita emailu, min. 6 neprázdnych znakov hesla, BCrypt hash, unikátnosť emailu) kontroluje `DefaultUserService` a `UserDao`.
  * Po úspechu používateľa rovno prihlási do `SessionContext`.

### 4. `DashboardController.java` (*Prehľad zákaziek*)
* **Volá:** `OrderDao` (`findByCustomerId`, `findByTechnicianId`, `findUnassigned`, `findAll`), `DeviceDao.findAll()`, `DeviceDao.findAllDeviceTypes()`, `UserDao.findAll()` (na lokálnu cache, aby tabuľka nerobila N+1 dotazov do DB).
* **Kde sa rieši rola (`configureRoleControls()` + `loadData()`):**
  * `CUSTOMER`: vidí iba svoje zákazky (`findByCustomerId`).
  * `TECHNICIAN`: vidí svoje priradené (`findByTechnicianId`) + voliteľne nepriradené (checkbox `includeUnassignedCheckBox`); tlačidlo *Nová zákazka* je skryté.
  * `AGENT` a `ADMIN`: vidia všetky zákazky (`findAll`) + checkbox `onlyUnassignedCheckBox`.
* **Filtrovanie a triedenie:** `ObservableList` → `FilteredList` (podľa textu a stavu) → `SortedList` (nabindovaný na `ordersTable.comparatorProperty()`). Stĺpec `Cena` je `TableColumn<Order, Double>` kvôli správnemu číselnému triedeniu; `Stav` má vlastnú `TableCell`, ktorá renderuje farebný badge `Label`.
* **Otvorenie detailu:** Dvojklik na riadok (`setRowFactory`) alebo tlačidlo *Otvoriť detail* otvorí modál `OrderDetailView`; po zatvorení ak `controller.isSaved()`, zavolá `loadData()`.

### 5. `OrderDetailController.java` (*Detail a editácia zákazky – modál*) – najkomplexnejší kontrolér
* **Volá:** `OrderDao` (`findById`, `writeTechnicianNotes`), `OrderService` (`assignTechnician`, `updateStatus`, `updateOrderParts`, `setPriceWithLabor`), `UserDao`, `DeviceDao`, `PartDao`.
* **Kde sa kontrolujú oprávnenia (`configurePermissions()`):**
  * `isClosed`: `true` ak je stav `CANCELLED` alebo `COMPLETED`.
  * `canAssignTechnician`: `!isClosed && (ADMIN || AGENT)`.
  * `canChangeStatus`: `ADMIN` (môže aj znovu otvoriť uzavretú zákazku), alebo `!isClosed && (AGENT || priradený TECHNICIAN)`.
  * `canEditTechnicalDetails` (poznámky, súčiastky, cena práce): `!isClosed && (ADMIN || priradený TECHNICIAN)`.
  * `assignToMeButton` (*Prevziať zákazku*): len `!isClosed && TECHNICIAN && technicianId == null`.
  * `CUSTOMER`: všetky editačné prvky sú vypnuté/skryté (poznámky technika ostávajú na čítanie ako správa zo servisu).
* **Kľúčové mechanizmy a ošetrené edge casy:**
  * **Súčiastky a `Spinner`:** drží si pracovnú mapu `workingPartQuantities` vs. `originalPartQuantities` (sklad v DB sa mení až po kliknutí na *Uložiť zmeny* cez `OrderService.updateOrderParts`). V `commitAndReadSpinnerQuantity()` ručne parsuje text z editora `Spinnera` (1–999), aby fungovalo aj napísanie čísla bez stlačenia Enter.
  * **Neaktívny priradený technik (`reloadAssignableTechnicians()` + `selectTechnicianInCombo()`):** do dropdownu sa načítajú aktívni technici/admini; ak má zákazka priradeného technika, ktorý bol neskôr deaktivovaný, pridá sa len pre zobrazenie s označením `(neaktívny)`, aby ho uloženie omylom neodpriradilo.
  * **Uloženie (`onSaveClicked()`):**
    * Pri prechode na `CANCELLED` uloží prípadnú zmenu poznámok, zmení stav (čo vráti súčiastky na sklad a vymaže cenu) a prípadne odpriradí technika.
    * Pri vrátení na `PENDING` spolu s odpriradením technika najprv zmení stav na `PENDING` a až potom odpriradí technika (inak by to `OrderService` zamietol).
    * Validuje cenu práce (`Double.isFinite`, `0 <= labor <= MAX_PRICE`) a prepočítava cenu cez `setPriceWithLabor(...)` **iba ak sa reálne zmenili súčiastky alebo cena práce** (`initialLaborText`), nie pri obyčajnej zmene poznámky.
    * Nastavuje `saved = true` hneď po každej úspešnej DB operácii, aby sa Dashboard obnovil aj v prípade čiastočnej chyby (napr. nedostatok súčiastok na sklade).

### 6. `NewOrderController.java` (*Nová zákazka*)
* **Volá:** `UserDao` (`findByRole(CUSTOMER)`, `findAllCountries`), `DeviceDao` (`findAllDeviceTypes`, `createDeviceType`, `create`), `UserService.createWalkInCustomer(...)`, `OrderService.createOrder(...)`.
* **Čo kontroluje:**
  * `canChooseCustomer`: iba `ADMIN` a `AGENT` (pre `CUSTOMER` je sekcia zákazníka skrytá a použije sa `SessionContext.getCurrentUser().id()`).
  * Tlačidlo `+` na pridanie typu zariadenia: len `canManageTechnicalLookups()` (`ADMIN`, `TECHNICIAN`).
  * Najprv validuje povinné polia zariadenia a problému (ešte predtým, než by vytvoril walk-in zákazníka v DB!).
  * Pri walk-in zákazníkovi vyžaduje adresu + aspoň telefón alebo email (kontroluje `DefaultUserService.createWalkInCustomer`).
  * Po vytvorení vyčistí formulár, obnoví zoznam zákazníkov a zobrazí vygenerovaný `SHIC-XXXXXXXX` kód.

### 7. `PartsController.java` (*Katalóg a sklad súčiastok*)
* **Volá:** `PartDao` (`findAll`, `findAllPartTypes`, `createPartType`, `create`, `update`).
* **Čo kontroluje:**
  * `canEdit = SessionContext.INSTANCE.canManageTechnicalLookups()` → pre `AGENT` je celý pravý editor aj tlačidlo `+` skryté (read-only).
  * Kliknutím na riadok tabuľky sa súčiastka načíta do formulára (`editingPart`); *Nová / Vyčistiť* aj *Obnoviť* formulár vyčistia.
  * Validácia v `onSavePartClicked()`: povinné polia (`type`, `brand`, `productNumber`, `stock`), číselný parsing (`,` aj `.`), kontrola `Double.isFinite`, `0 <= price <= 99_999_999.99`, `stock >= 0`.
  * Číselné triedenie stĺpcov `Cena` (`Double`) a `Sklad` (`Integer`) + `FilteredList` & `SortedList`.

### 8. `UsersController.java` (*Správa používateľov*)
* **Volá:** `UserDao` (`findAll`, `findByRole(CUSTOMER)`, `deactivate`, `reactivate`).
* **Čo kontroluje:**
  * `isAdmin`: `ADMIN` vidí všetkých, má filter roly, *Nový používateľ* a *Aktivovať / Deaktivovať*. `AGENT` vidí iba `CUSTOMER` a môže iba upravovať ich údaje (*Upraviť údaje* / dvojklik).
  * Ochrana proti vlastnej deaktivácii: `Objects.equals(current.id(), selected.id())` → `users.errorSelfDeactivate`.
  * Ochrana proti úprave neaktívneho účtu: `!user.active()` → `users.errorEditInactive`.
  * Číselné triedenie stĺpca `ID` (`Long`) + vyhľadávanie podľa `#ID`, mena, emailu, telefónu aj adresy.

### 9. `CreateUserController.java` (*Nový používateľ – modál, len Admin*)
* **Volá:** `UserDao` (`findAllCountries`, `createCountry`), `UserService.register(newUser, password)`.
* **Čo kontroluje:**
  * Tlačidlo `+` na novú krajinu je viazané na `canManageAllLookups()` (`ADMIN`).
  * Povinné polia (`*`) a zhoda hesiel (`password.equals(confirmPassword)`).
  * Obe polia hesla majú vlastné prepínacie oko.

### 10. `EditUserController.java` (*Úprava údajov používateľa – modál*)
* **Volá:** `UserDao` (`findAllCountries`, `findPasswordHashById`, `update`).
* **Čo kontroluje:**
  * V `setUser(...)` zistí cez `userDao.findPasswordHashById(user.id()) != null`, či má používateľ heslo (registrovaný účet potrebuje email povinne, walk-in zákazník ho má voliteľný, ale musí mu ostať aspoň telefón alebo email).
  * Normalizuje email cez `DefaultUserService.normalizeEmail(...)` a overuje `DefaultUserService.isValidEmail(...)`.
  * Ak Admin upravil sám seba, rovno aktualizuje `SessionContext.setCurrentUser(persisted)` (a `UsersController` zavolá `refreshHeader()`).

### 11. `ProfileController.java` (*Profil a nastavenia*)
* **Volá:** `UserDao` (`findAllCountries`, `update`), `UserService.changePassword(...)`.
* **Čo kontroluje:**
  * Sekcia 1 (osobné údaje): povinné polia + `normalizeEmail` + `isValidEmail`, po uložení aktualizuje `SessionContext` a hlavičku.
  * Sekcia 2 (zmena hesla): neprázdne polia, zhoda nového hesla s potvrdením, overenie starého hesla cez BCrypt v `UserService.changePassword`, 3 samostatné oči.
  * Sekcia 3 (nastavenia): živé prepnutie jazyka (`ShicApp.loadMainLayout("profile")`), témy (`LIGHT`/`DARK`) a motívu (`CLASSIC`/`CHRISTMAS`); metóda `syncThemeSelection()` drží `themeComboBox` zosynchronizovaný s tlačidlom v hornej lište.
