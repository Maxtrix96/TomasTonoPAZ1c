# GUI – FXML súbory a JavaFX prvky (SHIC)

Všetky FXML súbory sa nachádzajú v `src/main/resources/sk/upjs/ics/ui/`.
Každý FXML opisuje **rozloženie (štruktúru)** obrazovky alebo modálneho okna, zatiaľ čo **správanie** je v príslušnom kontroléri (`fx:controller="..."`) a **farby/vzhľad** sú v CSS (`light.css`, `dark.css`, `christmas.css`).

---

## 1. Slovník JavaFX prvkov a vlastností, ktoré používame

### A. Kontajnery (rozloženie prvkov)
| Prvok | Čo robí a ako vyzerá | Kde ho používame |
|---|---|---|
| **`VBox`** | Ukladá prvky **pod seba** (vertikálne) s medzerou `spacing`. | Takmer každý pohľad a karta (`.card`). |
| **`HBox`** | Ukladá prvky **vedľa seba** (horizontálne) s medzerou `spacing`. | Horná lišta, riadky s tlačidlami, filtre nad tabuľkou, pole hesla + oko. |
| **`FlowPane`** | Ukladá prvky vedľa seba ako `HBox`, ale ak sa už nezmestia do šírky okna, **automaticky ich zalomí na ďalší riadok** (tlačidlá sa neorežú na `...`). | Ľavá časť hornej navigácie v `ShicApp.fxml`. |
| **`StackPane`** | Ukladá prvky **na seba** (ako vrstvy). | 1) `contentContainer` v `ShicApp.fxml` (vkladajú sa sem aktívne obrazovky), 2) prekrývanie `PasswordField` a `TextField` pri oku na zobrazenie hesla. |
| **`GridPane`** | Mriežka s riadkami (`GridPane.rowIndex`) a stĺpcami (`GridPane.columnIndex`). Pomocou `<ColumnConstraints>` (napr. `percentWidth="50.0"`) určujeme pomer šírok stĺpcov a `GridPane.columnSpan="2"` spojí pole cez oba stĺpce. | Formuláre (Registrácia, Nová zákazka, Profil, Úprava/Vytvorenie používateľa) a zobrazenie detailov (Sledovanie, Detail zákazky). |
| **`ScrollPane`** | Obalí dlhší obsah, aby sa dal **rolovať (scrollovať)**, keď je okno menšie. `fitToWidth="true"` zabezpečí, že vnútorný obsah sa roztiahne presne na šírku okna (žiadny vodorovný scrollbar). | `TrackingView`, `NewOrderView`, `OrderDetailView`, `RegisterView`, `CreateUserView`, `EditUserView`, `ProfileView`. |
| **`Region`** | Neviditeľná „pružná medzera“ (spacer). Keď má `HBox.hgrow="ALWAYS"`, roztiahne sa na maximum a odtlačí prvky vpravo k pravému okraju. | `OrderDetailView` (hlavička a riadok s výslednou cenou), `DashboardView`. |

### B. Ovládacie prvky (vstupy a zobrazenie)
| Prvok | Čo robí a ako vyzerá | Kde ho používame |
|---|---|---|
| **`Label`** | Neprepisovateľný text (nadpis, popis poľa, stavový „badge“ ovál, červená chyba `.error-label`, zelený úspech `.success-label`). `wrapText="true"` dovolí textu zalomiť sa na viac riadkov. | Všetky obrazovky. |
| **`Button`** | Klikateľné tlačidlo. `onAction="#metoda"` zavolá metódu v kontroléri. `defaultButton="true"` znamená, že sa spustí aj stlačením **Enter**. | Všetky obrazovky. |
| **`TextField`** | Jednoriadkové textové pole. `promptText` je sivý pomocný text (placeholder), `onAction` reaguje na Enter. | Vyhľadávanie, meno, email, adresa, cena, tracking kód. |
| **`PasswordField`** | Textové pole, ktoré znaky zakrýva bodkami (`••••••`). Pri každom hesle je vedľa neho skrytý `TextField` + tlačidlo s ikonkou oka (Ikonli `FontAwesomeSolid.EYE` / `EYE_SLASH`). | `LoginView`, `RegisterView`, `CreateUserView`, `ProfileView`. |
| **`TextArea`** | Viacriadkové textové pole (`prefRowCount` = výška v riadkoch, `wrapText="true"` = zalamovanie riadkov). | Popis problému (`NewOrderView`), poznámky technika (`OrderDetailView`). |
| **`ComboBox`** | Rozbaľovací zoznam (dropdown). Pri čísleníkoch (`countries`, `device_types`, `part_types`) drží typ `Long` (ID) a cez `StringConverter` zobrazuje názov. | Filtre, výber stavu, technika, súčiastky, krajiny, typu zariadenia, jazyka a témy. |
| **`CheckBox`** | Zaškrtávacie políčko (áno/nie). | `DashboardView` (*Len nepriradené* pre Admina/Agenta, *Zobraziť aj nepriradené* pre Technika). |
| **`RadioButton` + `ToggleGroup`** | Prepínacie „guličky“, z ktorých môže byť v jednej skupine (`ToggleGroup`) vybratá vždy **práve jedna**. `<fx:define>` v FXML definuje nevizuálny objekt `ToggleGroup`, na ktorý sa guličky odkazujú cez `toggleGroup="$customerModeGroup"`. | `NewOrderView` (prepínanie *Existujúci zákazník* vs. *Nový walk-in zákazník*). |
| **`Spinner`** | Číselný vstup so šípkami hore/dole (`[ 1 ▲▼ ]`). Má `IntegerSpinnerValueFactory(1, 999, 1)` a `editable="true"` (dá sa číslo aj napísať klávesnicou). | `OrderDetailView` – výber počtu kusov (`Ks:`) pridávanej súčiastky. |
| **`TableView` + `TableColumn`** | Tabuľka s klikateľnými hlavičkami na triedenie stĺpcov. `<columnResizePolicy>` nastavené na `CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN` znamená, že stĺpce vždy vyplnia presnú šírku tabuľky bez prázdneho stĺpca navyše. | `DashboardView` (zákazky), `OrderDetailView` (súčiastky na zákazke), `PartsView` (sklad), `UsersView` (používatelia). |

### C. Dôležité FXML atribúty, na ktoré sa skúšajúci môže opýtať
* **`text="%kluc"` / `promptText="%kluc"`:** Znak `%` povie `FXMLLoader`u, aby text nečítal doslovne, ale našiel ho v `ResourceBundle` (`messages_sk.properties` alebo `messages_en.properties`). Takto funguje viacjazyčnosť.
* **`fx:id="nazov"`:** Prepojí konkrétny FXML prvok s premennou `@FXML private ... nazov;` v kontroléri.
* **`styleClass="..."`:** Priradí CSS triedu z `light.css` / `dark.css` (viac tried sa oddeľuje čiarkou, napr. `styleClass="nav-secondary, theme-toggle-button"`).
* **`visible="false" managed="false"`:**
  * `visible="false"` prvok iba zneviditeľní, ale stále zaberá prázdne miesto v layoute.
  * `managed="false"` ho vyradí z výpočtu rozloženia, takže nezaberá žiadne miesto (preto ich vždy prepíname spolu cez pomocnú metódu `setVisibleAndManaged(...)`).
* **`minWidth="-Infinity"`:** Znamená `USE_PREF_SIZE` – zakáže JavaFX zmenšiť tlačidlo alebo label pod jeho potrebnú šírku, takže text sa nikdy neoreže na `...`.

---

## 2. Prehľad všetkých 11 FXML súborov

### Hlavná kostra a 6 obrazoviek v hlavnom okne (prepínajú sa v `contentContainer`)

1. **`ShicApp.fxml`** – *Hlavné okno aplikácie (rám)*
   * **Čo zobrazuje:** Hornú navigačnú lištu (`.header-bar`) a pod ňou prázdny `StackPane` (`contentContainer`), do ktorého sa vkladá práve otvorená obrazovka.
   * **Prvky:** Vľavo `FlowPane` s logom `SHIC Servis` (vo vianočnom móde má zlatú vločku) a 6 navigačnými tlačidlami (*Sledovanie zákazky*, *Prehľad zákaziek*, *Nová zákazka*, *Súčiastky*, *Používatelia*, *Profil*). Vpravo `HBox` prilepený k pravému okraju s menom/rolou používateľa (`userBadgeLabel`), tlačidlami *Prihlásiť sa / Registrácia / Odhlásiť sa*, prepínačom jazyka (`SK`/`EN`) a prepínačom témy (*Tmavý/Svetlý režim*).

2. **`TrackingView.fxml`** – *Verejné sledovanie zákazky (úvodná obrazovka bez prihlásenia)*
   * **Čo zobrazuje:** Vyhľadávaciu kartu na zadanie `tracking_code` (`SHIC-XXXXXXXX`), ukážkové kódy z DB, kartu výsledku (`resultCard` – zobrazí sa až po nájdení zákazky) a spodnú kartu s výzvou na prihlásenie/registráciu (`ctaCard` – po prihlásení sa skryje).
   * **Prvky:** `ScrollPane` + centrovaný `VBox` (`maxWidth="920"`), `TextField` + `Button`, `Label` pre chybu a ukážkové kódy, v karte výsledku farebný stavový badge (`statusBadgeLabel`) a `GridPane` (kód, zariadenie, typ servisu, popis problému, dátumy prijatia/opravy/odovzdania, cena).

3. **`DashboardView.fxml`** – *Prehľad zákaziek (po prihlásení)*
   * **Čo zobrazuje:** Hlavnú pracovnú tabuľku zákaziek filtrovanú podľa prihlásenej role.
   * **Prvky:** Hlavička s tlačidlami *Obnoviť* a *Nová zákazka* (pre technika skryté). Pod ňou filtračná lišta (`TextField` vyhľadávanie, `ComboBox` filter stavu, 2 `CheckBox`y podľa role, tlačidlo *Otvoriť detail*). Najväčšiu časť zaberá `TableView` s 8 stĺpcami: *Kód*, *Zariadenie*, *Zákazník*, *Technik*, *Typ servisu*, *Stav* (farebný badge), *Prijaté*, *Cena*.

4. **`NewOrderView.fxml`** – *Nová servisná zákazka*
   * **Čo zobrazuje:** Formulár na zaevidovanie novej zákazky (vidí Zákazník, Agent aj Admin; Technik ju nemá).
   * **Prvky:** V `ScrollPane` dve karty:
     * **Sekcia zákazníka** (len pre Agenta a Admina): 2 `RadioButton`y (*Existujúci zákazník* vs. *Nový walk-in zákazník*). Pri existujúcom je `ComboBox<User>` s `#ID`, kontaktom a adresou; pri walk-in sa zobrazí `GridPane` formulár (meno, priezvisko, email, telefón, adresa, krajina + hint, že treba aspoň telefón alebo email).
     * **Sekcia zariadenia a problému:** `ComboBox` typ zariadenia + tlačidlo `+` (len Admin/Technik), `ComboBox` typ servisu, polia značka, model, sériové číslo, `TextArea` popis problému, chybový/úspešný label (s novým `tracking_code`) a tlačidlo *Vytvoriť zákazku*.

5. **`PartsView.fxml`** – *Katalóg a sklad súčiastok (Admin, Technik, Agent)*
   * **Čo zobrazuje:** Vľavo vyhľadávateľnú tabuľku všetkých súčiastok na sklade; vpravo bočný editor (`editorPanel` – vidí len Admin a Technik, Agent má sklad iba na čítanie).
   * **Prvky:** Horný filter (`TextField` + `ComboBox` typ súčiastky), `TableView` (6 stĺpcov: *Názov*, *Typ*, *Značka*, *Produktové číslo*, *Cena*, *Sklad*), a v bočnom paneli formulár na vytvorenie/úpravu súčiastky (vrátane tlačidla `+` na pridanie typu súčiastky do `part_types`, *Nová / Vyčistiť* a *Uložiť súčiastku*).

6. **`UsersView.fxml`** – *Správa používateľov (Admin a Agent)*
   * **Čo zobrazuje:** Prehľad účtov v systéme (Admin vidí všetkých, Agent len zákazníkov).
   * **Prvky:** Hlavička s *Obnoviť* a *Nový používateľ* (len Admin), filtračná lišta (`TextField`, `ComboBox` roly len pre Admina, tlačidlá *Upraviť údaje* a *Aktivovať / Deaktivovať* len pre Admina), `TableView` so 7 stĺpcami (*ID*, *Meno a priezvisko*, *Rola*, *Email*, *Telefón*, *Adresa*, *Stav účtu* – zelený/červený badge).

7. **`ProfileView.fxml`** – *Profil a nastavenia (všetci prihlásení)*
   * **Čo zobrazuje:** Tri samostatné karty v `ScrollPane`:
     1. **Osobné údaje:** `GridPane` s menom, priezviskom, emailom, telefónom, adresou a krajinou + *Uložiť osobné údaje*.
     2. **Zmena hesla:** 3 polia (aktuálne, nové, potvrdenie), každé má vlastný `StackPane` (`PasswordField` + `TextField`) a tlačidlo oka + *Zmeniť heslo*.
     3. **Jazyk a vzhľad:** 3 `ComboBox`y vedľa seba – *Jazyk aplikácie* (SK/EN), *Farebná téma* (Svetlý/Tmavý), *Motív* (Klasický Copper / Vianočný).

---

### 4 modálne okná (otvárajú sa ako samostatný `Stage` s `Modality.APPLICATION_MODAL`)

8. **`LoginView.fxml`** – *Prihlásenie* (fixná veľkosť `420×295`, `resizable=false`)
   * **Prvky:** `TextField` email, `PasswordField` + skrytý `TextField` + tlačidlo oka, červený `errorLabel`, tlačidlá *Zrušiť* a *Prihlásiť sa* (`defaultButton`).

9. **`RegisterView.fxml`** – *Registrácia zákazníka* (`500×620`, v `ScrollPane`)
   * **Prvky:** `GridPane` s menom, priezviskom, emailom, heslom + okom (odkrýva obe polia naraz), potvrdením hesla, telefónom (voliteľný), adresou, `ComboBox` krajiny (`countries`), `errorLabel`, tlačidlá *Zrušiť* a *Vytvoriť účet*.

10. **`OrderDetailView.fxml`** – *Detail a editácia zákazky* (`940×720`, otvára sa dvojklikom alebo tlačidlom *Otvoriť detail* na Dashboarde)
    * **Prvky:** Hlavička s `trackingCodeBadge` a tlačidlom *Prevziať zákazku* (len pre Technika pri nepriradenej otvorenej zákazke). Vnútri `ScrollPane` sú 3 karty:
      1. **Zariadenie a zákazník:** `GridPane` na čítanie (zákazník s `#ID`/kontaktom/adresou, zariadenie + S/N, typ servisu, popis problému, 4 dátumy).
      2. **Správa zákazky:** `ComboBox` stavu, `ComboBox` priradeného technika, `TextArea` poznámky technika.
      3. **Potrebné súčiastky (sklad):** lišta `partsEditToolbar` (`ComboBox` súčiastok so skladom a cenou, `Spinner` kusov, *Pridať / Nastaviť*, *Odobrať vybranú*), `TableView` priradených súčiastok (4 stĺpce), a spodný cenový riadok (*Súčiastky spolu*, `TextField` *Cena práce*, *Výsledná cena*).
    * Dole: `errorLabel`, `statusMessageLabel`, *Zavrieť* a *Uložiť zmeny*.

11. **`CreateUserView.fxml`** (`520×640`) a **`EditUserView.fxml`** (`500×490`) – *Vytvorenie a úprava používateľa*
    * **`CreateUserView.fxml`** (len Admin): `ComboBox` roly (všetky 4 roly), meno, priezvisko, email, telefón, 2× heslo s vlastnými okami, adresa, `ComboBox` krajiny + tlačidlo `+` na pridanie novej krajiny.
    * **`EditUserView.fxml`** (Admin pre všetkých, Agent len pre zákazníkov): podnadpis s menom a rolou, `GridPane` s menom, priezviskom, emailom (pre walk-in označený ako voliteľný), telefónom, adresou a krajinou (bez hesla a bez zmeny roly).
