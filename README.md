# LinksPockets

App Android per salvare link in SQLite locale, senza backend o account.
UI Android Compose con MVI; data e domain in una libreria Kotlin Multiplatform.
Il modulo iOS espone una schermata UIKit vuota, senza app host Xcode.

## Funzionalità

- Lista dei link, dal più recente al meno recente, e apertura nel browser di sistema.
- Inserimento e modifica con nome e URL HTTP/HTTPS obbligatori.
- Checkbox **È un canale** nello stesso form: ogni salvataggio crea un solo record.
  Le categorie sono obbligatorie per i link normali, facoltative per i canali.
- Categorie multiple, inserite separate da virgole, normalizzate con trim e senza duplicati.
- Associazione facoltativa a un canale tramite menu dei soli link con `isCanale = true`,
  oppure **Nessun canale**. Il record in modifica non compare fra i propri canali.
- Ricerca per nome, URL, canale e categorie, senza distinguere maiuscole/minuscole.
- Dialog filtri con selezione multipla delle categorie e checkbox **Solo canali**.
  Le categorie sono combinate in OR; ricerca, categorie e flag sono combinati in AND.
  **Applica** conferma la bozza, **Annulla** lascia invariati i filtri applicati.
  **Azzera selezione** azzera anche il flag. Il badge conta i filtri attivi.
- Eliminazione con conferma; rinomina/eliminazione di un canale aggiorna le
  associazioni senza eliminare i link collegati. Togliere **È un canale** svuota
  le associazioni precedenti allo stesso modo.
- Tab **Link** e **Categorie**; i canali sono nella lista Link, non in una tab separata.
- Catalogo categorie con colore persistente e badge colorati sui link.
  Toccando una categoria si apre Link con il solo filtro di quella categoria.
- Menu **⋮ → Impostazioni → Tema**, con preferenza chiaro/scuro salvata localmente.
- Errori recuperabili e retry senza perdere gli input; blocco dei tap duplicati.

## Moduli e architettura

Le dipendenze sono `androidApp → composeApp ← iosApp`.

- `:composeApp`: libreria Kotlin Multiplatform con target Android, JVM per i test,
  iOS ARM64 e simulatore ARM64. Sorgenti in
  `composeApp/src/commonMain/kotlin/it/linkspockets/`: domain, data e moduli Koin.
  Schema SQLDelight in `composeApp/src/commonMain/sqldelight/it/linkspockets/database/`.
  Test domain in `src/commonTest/`, SQLite reale in `src/jvmTest/`.
- `:androidApp`: applicazione Android, sorgenti in
  `androidApp/src/main/kotlin/it/linkspockets/`, test locali JVM in `src/test/kotlin/`.
  `presentation/App.kt` gestisce tema e navigazione; `presentation/link/` contiene
  stato, intent, effetti, ViewModel, route, screen, selettore canali e filtri.
  `presentation/category/` gestisce il catalogo; `presentation/settings/` il tema.
  `di/` registra driver, preferenze Android e ViewModel.
- `:iosApp`: libreria KMP che produce il framework statico `LinksPockets`.
  `iosApp/src/iosMain/kotlin/it/linkspockets/presentation/MainViewController.kt`
  espone una schermata UIKit vuota. Non include un progetto Xcode host o una `.app`.
  Il driver iOS è registrato in `di/IosModule.kt` per il futuro wiring.

Domain non dipende da Android, Compose, Koin o SQLDelight. Validazione e
normalizzazione restano negli use case. Data converte i record SQLDelight in
modelli domain ed esegue le query sul dispatcher iniettato.

`LinkViewModel` estende `BaseEffectViewModel<LinkIntent, LinkState, LinkEffect>`:
la UI invia intent con `dispatch`, lo stato immutabile è l'unica fonte di verità.
Il datasource usa il dispatcher DB, gli intent `Dispatchers.Main.immediate`.
Le operazioni sono in `viewModelScope`; la cancellazione non viene trasformata
in errore UI. `LinkRoute` raccoglie lo stato rispettando il lifecycle e consuma
gli effetti in un solo punto quando la schermata è attiva.

Koin usa constructor injection: `dataModule` registra database, datasource,
repository e dispatcher qualificato; `domainModule` gli use case;
`presentationModule` i ViewModel, recuperati con `koinViewModel()`.
I test usano `koinApplication` isolato e chiudono il container e il driver.

## Database e migrazioni

Il file resta **`links.db`**, l'application ID Android **`it.linkspockets`**.
Schema corrente **v7**:

- `link`: `id` automatico, `nome`, `url`, `canale` testuale e `isCanale`
  (booleano rappresentato in SQLite come INTEGER, default false).
- `link_categoria`: `link_id`, `categoria`, `ordine`, con chiave composta
  `(link_id, categoria)` e foreign key al link.
- `categoria`: nome e colore, con default `GRAY`.

`Link.sq` contiene schema e query; `Categoria.sq` il catalogo. Non esiste più
una tabella `canale`. `LinkEntry` e `LinkDraft` espongono `isCanale: Boolean`.
L'associazione resta per nome nel campo `link.canale`, senza nuova foreign key.
Inserimento, aggiornamento delle categorie e pulizia delle associazioni
avvengono in transazione, anche con foreign key SQLite disabilitate.

Le migrazioni storiche `1.sqm`–`5.sqm` sono conservate. **`6.sqm`**:

1. aggiunge `isCanale`, lasciando i link esistenti non marcati;
2. trasferisce ogni vecchio canale in un nuovo link marcato, assegnando ID
   successivi ai link esistenti e conservando nome, URL e categoria non vuota;
3. conserva i link originali, gli ID, le categorie, i colori e i nomi dei canali associati;
4. elimina la vecchia tabella solo dopo il trasferimento.

Record con lo stesso nome/URL non vengono fusi: nessun dato viene deduplicato
implicitamente. La categoria singola dei vecchi canali diventa un'associazione
in `link_categoria`; i nuovi canali possono avere categorie multiple.
Il database non viene cancellato o ricreato nelle installazioni esistenti.

## Navigazione, tema e lifecycle

AndroidX Navigation 3 mantiene Link come radice e il tab Categorie come
seconda destinazione; i cambi tab non accumulano duplicati. Indietro da
Categorie torna a Link. Le entry conservano lo stato saveable, incluso lo
scroll; i ViewModel restano nello scope dell'Activity, condividendo filtri e
form. I dialog non sono destinazioni del back stack.

Il tema cambia solo l'app e le barre di sistema. È salvato nelle
SharedPreferences private `settings`, chiave `app_theme`; default chiaro.
`SettingsViewModel` usa `ObserveThemeUseCase` e `SetThemeUseCase`. Il repository
Android salva sul dispatcher IO iniettato e conserva il tema precedente in
caso di errore. I test delle preferenze non richiedono dispositivi.

## Build Android

Requisiti: JDK **17**, Android SDK 36 e SDK 35 per la libreria condivisa.
Non sono necessari backend o permessi di rete; il browser è esterno.

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :androidApp:assembleDebug
```

APK: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.
In Android Studio aprire la root e selezionare `androidApp`, con Gradle JDK 17.
Con dispositivo/emulatore già collegato, l'installazione esplicita usa
`./gradlew :androidApp:installDebug`. `composeApp` è una libreria, non un'app.

## Framework iOS

Richiede Xcode completo, non solo Command Line Tools, e JDK 17.

```bash
./gradlew :iosApp:linkDebugFrameworkIosSimulatorArm64
./gradlew :iosApp:linkDebugFrameworkIosArm64
```

Output simulatore:
`iosApp/build/bin/iosSimulatorArm64/debugFramework/LinksPockets.framework`.
Da Swift: `MainViewControllerKt.MainViewController()` dopo `import LinksPockets`.
Serve un progetto host Xcode per visualizzare la schermata. Per una build phase:
`./gradlew :iosApp:embedAndSignAppleFrameworkForXcode`.

## Test

```bash
./gradlew :composeApp:jvmTest
./gradlew :androidApp:testDebugUnitTest
./gradlew :androidApp:testDebugUnitTest --tests 'it.linkspockets.presentation.link.LinkViewModelTest'
./gradlew :androidApp:testDebugUnitTest --tests 'it.linkspockets.di.KoinModulesTest'
git diff --check
```

Test domain con repository fake; test MVI con dispatcher virtuali; SQLite
reale per mapping, persistenza, migrazioni, associazioni e transazioni.
Le migrazioni verificano anche la conservazione di record omonimi e colori.
Per evoluzioni successive aggiungere `.sqm`, non modificare soltanto il CREATE TABLE.
