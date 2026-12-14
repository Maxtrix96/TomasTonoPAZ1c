# Logovanie v projekte SHIC (SLF4J + Logback)

Tento súbor zhŕňa všetko, čo treba vedieť o logovaní na obhajobu (podľa 10. prednášky `paz1c-10.pdf` a nášho reálneho kódu).

---

## 1. Prečo používame logovanie a nie `System.out.println`?
* `System.out.println` sa nedá centrálne vypnúť ani filtrovať podľa dôležitosti, nevypisuje presný čas, vlákno ani triedu, odkiaľ správa prišla, a nevie sa bez zmeny kódu presmerovať do súboru.
* **Logovací framework** nám dáva:
  * **úrovne závažnosti** (`TRACE`, `DEBUG`, `INFO`, `WARN`, `ERROR`),
  * **jednotný formát** (čas, vlákno, úroveň, trieda, správa),
  * **centrálnu konfiguráciu** v `logback.xml` (bez rekompilácie Java kódu vieme zmeniť úroveň pre náš kód aj pre externé knižnice),
  * **rýchle prepnutie výstupu** (konzola, súbor s rotáciou, alebo oboje).

---

## 2. SLF4J vs. Logback (fasáda vs. implementácia)
V `pom.xml` máme dve knižnice:
1. **`org.slf4j:slf4j-api`** – **fasáda (rozhranie)**. V našich Java triedach importujeme *iba* `org.slf4j.Logger` a `org.slf4j.LoggerFactory`. Náš kód teda vôbec nezávisí od konkrétnej logovacej knižnice.
2. **`ch.qos.logback:logback-classic`** – **konkrétna implementácia** SLF4J, ktorá reálne formátuje a vypisuje správy (a číta `src/main/resources/logback.xml`).

```java
private static final Logger logger = LoggerFactory.getLogger(DefaultUserService.class);
```
* **Prečo `private static final`?** Jeden `Logger` na celú triedu (nemusí sa vytvárať pre každú inštanciu) a názov loggera sa automaticky nastaví na plný názov triedy (`sk.upjs.ics.users.DefaultUserService`), podľa ktorého ho vieme v `logback.xml` filtrovať.
* **Alternatíva z Lomboku (`@Slf4j`):** vygeneruje presne to isté pole `log`, my sme použili explicitný zápis cez `LoggerFactory.getLogger(...)`, aby bol hneď čitateľný.
* **Prečo používame `{}` namiesto `+` (parametrizované logovanie)?**
  ```java
  logger.info("Order id={} status changed {} -> {}", orderId, existing.orderStatus(), newStatus);
  ```
  Pri `{}` sa výsledný text poskladá **až vtedy**, ak je daná úroveň logovania naozaj zapnutá (šetrí pamäť aj CPU). Pri spájaní cez `+` by sa reťazec vytváral zbytočne aj pri vypnutých `DEBUG` logoch.

---

## 3. Úrovne logovania (od najpodrobnejšej po najvážnejšiu)

| Úroveň | Kedy ju použiť | Príklad v SHIC |
|---|---|---|
| **`TRACE`** | Extrémne detailné sledovanie krokov (zvyčajne vypnuté). | Nepoužívame. |
| **`DEBUG`** | Diagnostické informácie pre programátora pri ladení (SQL dotazy, connection pool). | Vypisujú knižnice (Spring JDBC, HikariCP, Testcontainers), u nás utlmené cez `<root level="WARN">`. |
| **`INFO`** | Dôležité bežné udalosti v aplikácii (štart, vytvorenie záznamu, zmena stavu). | Registrácia používateľa, prihlásenie, vytvorenie zákazky, zmena stavu, demo seed. |
| **`WARN`** | Neočakávaná alebo podozrivá situácia, ktorá ale aplikáciu nezhodí. | Neúspešný pokus o prihlásenie (zlé heslo, neaktívny účet, neznámy účet), zlyhaná zmena hesla. |
| **`ERROR`** | Vážna chyba / výnimka, ktorá prerušila operáciu (vždy logujeme aj objekt výnimky `e` ako posledný argument, aby sa vypísal stacktrace). | Zlyhanie pripojenia k PostgreSQL pri štarte (`ShicApp`), zlyhanie `DemoDataSeeder`. |

---

## 4. Rozbor nášho `src/main/resources/logback.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>

    <logger name="sk.upjs.ics" level="INFO"/>

    <root level="WARN">
        <appender-ref ref="CONSOLE"/>
    </root>
</configuration>
```

* **Čo sa stane bez `logback.xml`?** Logback sa prepne do predvoleného režimu `DEBUG` pre úplne všetko a konzolu zahltia stovky riadkov zo Springu, HikariCP a Testcontainers.
* **`<appender name="CONSOLE" ...>`:** určuje cieľ výstupu (`ConsoleAppender` = štandardný výstup / terminál). Ak by sme chceli logovať aj do súboru s dennou rotáciou a limitom veľkosti (ako v prednáškovom `entrance-master`), pridali by sme druhý appender `RollingFileAppender` s `SizeAndTimeBasedRollingPolicy`.
* **Význam značiek v `<pattern>`:**
  * `%d{HH:mm:ss.SSS}` – presný čas záznamu vrátane milisekúnd,
  * `[%thread]` – názov vlákna (napr. `[JavaFX Application Thread]` alebo `[main]` v testoch),
  * `%-5level` – úroveň logu zarovnaná doľava na 5 znakov (`INFO `, `WARN `, `ERROR`),
  * `%logger{36}` – skrátený názov triedy (napr. `s.u.ics.users.DefaultUserService`),
  * `%msg` – samotná správa,
  * `%n` – zalomenie riadku podľa OS (LF na Linuxe, CRLF na Windowse).
* **`<logger name="sk.upjs.ics" level="INFO"/>`:** hierarchicky zapína úroveň `INFO` (a vyššie: `WARN`, `ERROR`) pre celý náš balíček `sk.upjs.ics` a všetky jeho podbalíčky (`users`, `orders`, `ui`...).
* **`<root level="WARN">`:** pre všetko ostatné (externé knižnice) zobrazuje iba `WARN` a `ERROR`, a posiela výstup do appenderu `CONSOLE`.

---

## 5. Bezpečnosť a ochrana osobných údajov v logoch (10. prednáška, slajd 15)
Zlaté pravidlo z prednášky: **do logov NIKDY nepatria osobné údaje (PII) ani citlivé tajomstvá!**

* **Čo u nás NIKDY nelogujeme:**
  * mená a priezviská,
  * emailové adresy, telefónne čísla, adresy,
  * heslá (ani v plaintexte, ani ich BCrypt hash),
  * roly používateľov (`ADMIN`, `TECHNICIAN`) – pretože v malej prevádzke s jedným adminom alebo technikom by aj samotná rola nepriamo prezradila identitu človeka.
* **Čo logujeme:** iba technické identifikátory (`id`, `customerId`, `technicianId`, `trackingCode`, stav a počet súčiastok).
* **Pozor pri výnimkách:** pri `logger.error("Failed to connect to database during startup", e)` posielame výnimku `e` ako druhý parameter (nie `+ e.getMessage()`), aby Logback korektne zapísal aj celý stacktrace.

---

## 6. Kde všade v našom projekte logujeme?

| Súbor | Úroveň | Čo presne loguje |
|---|---|---|
| **`ShicApp.java`** | `ERROR` | Zlyhanie pripojenia k PostgreSQL pri štarte aj výpadok databázy za behu aplikácie (globálny `UncaughtExceptionHandler` + `Alert`). |
| **`DemoDataSeeder.java`** | `INFO`, `ERROR` | Po vložení demo dát vypíše 3 vygenerované demo `trackingCode`; pri chybe zaloguje `ERROR`. |
| **`DefaultUserService.java`** | `INFO`, `WARN` | `INFO`: registrácia (`id={}`), vytvorenie walk-in (`id={}`), úspešné prihlásenie (`id={}`), zmena hesla (`id={}`). `WARN`: neúspešné prihlásenie (neznámy účet / neaktívny alebo walk-in účet / zlé heslo), zlyhaná zmena hesla. |
| **`DefaultOrderService.java`** | `INFO` | Vytvorenie zákazky (`id`, `code`, `customerId`), priradenie technika (`technicianId`, `orderId`), zmena stavu (`old -> new`), zmena počtu súčiastok (`orderId`, `count`). |

---

## 7. Možné otázky skúšajúceho na obhajobe

1. **Prečo máte v `pom.xml` `slf4j-api` aj `logback-classic`?**
   * `slf4j-api` je iba rozhranie (fasáda), cez ktoré voláme logger v kóde. `logback-classic` je samotná implementácia, ktorá logy spracuje a naformátuje podľa `logback.xml`. Ak by sme chceli prejsť na iný framework (napr. Log4j2), stačí vymeniť závislosť v `pom.xml` bez jedinej zmeny v Java kóde.
2. **Prečo nelogujete email pri neúspešnom prihlásení?**
   * Email je osobný údaj (PII) – podľa 10. prednášky do logov nepatrí. Ak účet existuje, zalogujeme iba technické `id` používateľa; ak neexistuje, zalogujeme iba `"Failed login attempt: unknown account"`.
3. **Ako by ste zapli ukladanie logov do súboru?**
   * V `logback.xml` by sme pridali `RollingFileAppender` (napr. do `logs/shic.log` s dennou rotáciou `SizeAndTimeBasedRollingPolicy`) a v `<root>` pridali `<appender-ref ref="FILE"/>` – bez akéhokoľvek zásahu do Java kódu.
4. **Prečo sa v testoch zobrazuje `[main]` a v bežiacej aplikácii `[JavaFX Application Thread]`?**
   * Značka `[%thread]` v `<pattern>` vypisuje názov aktuálneho vlákna – JUnit testy bežia v hlavnom vlákne `main`, zatiaľ čo kliknutia v JavaFX GUI bežia na `JavaFX Application Thread`.
