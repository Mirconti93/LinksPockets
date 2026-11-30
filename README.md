# LinksPockets

App Android per salvare link in un database SQLite locale, senza backend o account.
UI Android Compose con MVI; data e domain in una libreria Kotlin Multiplatform.
Il modulo iOS espone una schermata UIKit vuota, senza ancora un'app host Xcode.

## Funzionalità

- Lista dei link, dal più recente al meno recente.
- Inserimento link con nome, URL e almeno una categoria obbligatori; canale facoltativo,
  selezionabile da un menu a tendina dei canali salvati (oppure **Nessun canale**).
- Creazione di un canale dal form link con **+ Nuovo canale**, senza perdere gli
  input del link, e selezione automatica del canale appena salvato.
- Form **+ Canale** nella barra superiore: nome univoco e URL HTTP/HTTPS obbligatori,
  categoria facoltativa, conferma al salvataggio e gestione dei duplicati.
- Validazione di base degli URL HTTP/HTTPS e trim dei campi.
- Apertura dei link nel browser di sistema.
- Eliminazione con conferma.
- Menu **⋮ → Impostazioni → Tema** nella barra superiore per scegliere
  **Chiaro (Light mode)** o **Scuro (Dark mode)**, con preferenza salvata.
- Persistenza nel file `links.db`, nella sandbox dell'app, anche dopo la chiusura.
- Gestione degli errori e retry, con blocco dei tap duplicati durante le operazioni.

## Moduli

```text
androidApp/                               # Modulo Gradle :androidApp, app Android
  src/main/
    AndroidManifest.xml
    kotlin/it/linkspockets/
      MainActivity.kt                     # Application, Activity e barre di sistema
      data/settings/
        SharedPreferencesThemeRepository.kt # Preferenza tema Android
      di/
        AndroidModule.kt                  # Driver SQLite Android
        InitKoin.kt                       # Avvio del grafo Koin
        PresentationModule.kt             # Registrazione del ViewModel
      presentation/
        App.kt                            # Tema e koinViewModel()
        BaseViewModel.kt                  # Classi base presentation
        LinkValidationMessages.kt         # Errori domain → messaggi UI
        link/
          LinkIntent.kt
          LinkState.kt
          LinkEffect.kt
          LinkViewModel.kt
          LinkRoute.kt
          LinkScreen.kt
          ChannelSelector.kt              # Menu canali salvati e creazione dal link
        channel/
          ChannelState.kt                 # Stato, intent ed effetto di conferma
          ChannelViewModel.kt             # Validazione e salvataggio MVI
          AddChannelDialog.kt             # Form Nuovo canale
        settings/
          SettingsMenu.kt                 # Menu con i tre puntini
          SettingsDialog.kt               # Sezione Impostazioni e scelta tema
          SettingsState.kt
          SettingsViewModel.kt
  src/test/kotlin/                        # Test MVI e wiring Koin completo
  build.gradle.kts

composeApp/                               # Modulo Gradle :composeApp, libreria KMP
  src/commonMain/
    kotlin/it/linkspockets/
      data/
        datasource/                       # Accesso SQLDelight
        mapper/                           # Record SQLite → modelli domain
        repository/                       # Implementazione LinkRepository
      domain/
        model/                            # LinkEntry, LinkDraft, errori
        repository/                       # Contratto LinkRepository
        usecase/                          # Observe, Add, Delete, Validate
      di/
        DataModule.kt                     # Database, datasource, repository, dispatcher
        DomainModule.kt                   # Use case
    sqldelight/it/linkspockets/database/Link.sq
  src/commonTest/                         # Test domain senza DB
  src/jvmTest/                            # Test SQLite reale e persistenza
  build.gradle.kts

iosApp/                                   # Modulo Gradle :iosApp, libreria KMP per iOS
  src/iosMain/kotlin/it/linkspockets/
    di/IosModule.kt                       # Driver SQLite iOS
    presentation/MainViewController.kt    # Schermata UIKit vuota
  build.gradle.kts                        # Framework LinksPockets per device/simulatore
```

`androidApp`, `iosApp` e `composeApp` sono moduli Gradle indipendenti nella root.
L'app Android usa i source set standard `src/main` e `src/test`.
`iosApp` è una libreria Kotlin Multiplatform con target iOS ARM64 e simulatore ARM64:
il suo `src/iosMain` è un source set standard KMP, non un modulo separato.
Entrambi i moduli di piattaforma dipendono da `composeApp`, mai il contrario.
La libreria condivisa mantiene i target iOS per fornire data/domain a `iosApp`,
ma non produce più un framework: il framework `LinksPockets` è prodotto da `iosApp`.

Le funzionalità di gestione link restano disponibili solo su Android.
Su iOS `MainViewController()` crea una schermata UIKit vuota con sfondo adattivo
chiaro/scuro. Non viene ancora avviato Koin né aperto il database dalla schermata.
Il driver iOS è disponibile in `iosModule` per il futuro wiring dell'app.

## Impostazioni e tema

Il menu con i tre puntini nella **barra dell'app** apre la voce **Impostazioni**.
La scelta fra tema chiaro e scuro applica subito i colori Material 3 a schermata,
form e dialog e aggiorna l'aspetto delle barre di sistema Android. Non cambia
il tema globale del dispositivo. Per preservare il comportamento precedente,
il tema predefinito è chiaro.

La preferenza è salvata nelle SharedPreferences private `settings`, chiave
`app_theme`, e viene ripristinata all'avvio senza modificare `links.db`.
`SettingsViewModel` usa `ObserveThemeUseCase` e `SetThemeUseCase`; il repository
Android esegue il salvataggio sul dispatcher IO iniettato. In caso di errore
resta attivo il tema precedente e la scelta può essere ripetuta. Valori mancanti
o non riconosciuti vengono trattati come tema chiaro. I test JVM del repository
usano un test double di SharedPreferences; non richiedono un dispositivo Android.

## Database

La tabella `link` contiene `nome`, `url`, `canale` (TEXT NOT NULL)
più `id` (INTEGER PRIMARY KEY AUTOINCREMENT). Le categorie multiple sono salvate
in `link_categoria`: `link_id` (foreign key al link), `categoria` (testo non vuoto)
e `ordine`. La chiave primaria composta `(link_id, categoria)` impedisce duplicati
per link; la stessa categoria può essere associata a link diversi. Schema e query:

`composeApp/src/commonMain/sqldelight/it/linkspockets/database/Link.sq`.

La migrazione `3.sqm` porta lo schema alla versione 4, conservando ID, nome,
URL, canale e categoria di ogni link esistente come prima associazione, senza
toccare i canali. Inserimento del link e delle categorie ed eliminazione delle
relative associazioni avvengono in transazione (cleanup esplicito anche con
foreign key SQLite disabilitate). Il dominio usa `categorie: List<String>`;
`AddLinkUseCase` elimina spazi esterni, voci vuote e duplicati (case-sensitive),
mantenendo l'ordine di inserimento. È richiesta almeno una categoria non vuota.
Nel form Android le categorie si inseriscono separate da virgole; gli input
restano invariati in caso di errore per consentire il retry. Le categorie dei
canali restano singole e facoltative.

La tabella `canale`, definita in `Canale.sq` nella stessa directory, contiene:

- `id`: chiave primaria automatica.
- `nome`: obbligatorio, non vuoto e univoco (confronto SQLite case-sensitive).
- `url`: obbligatorio e non vuoto.
- `categoria`: facoltativa, nullable.

Sono disponibili query SQLDelight per inserimento, lettura ordinata per nome ed
eliminazione. La migrazione `2.sqm` aggiunge la tabella ai database esistenti
(versione schema 3), senza modificare i link. Il campo testuale `link.canale`
resta testuale, senza introdurre una foreign key: il form link memorizza il nome
scelto dal menu, mantenendo compatibili i link esistenti. Il form Android
**+ Canale** salva tramite `AddChannelUseCase`,
normalizzando gli spazi e salvando la categoria vuota come NULL. I duplicati
mostrano un errore senza modificare il canale esistente. Durante il salvataggio
sono bloccati tap ripetuti, modifiche e chiusura del form; in caso di errore gli
input sono conservati per la correzione o il retry.

Le card di link e canali sono interamente cliccabili per aprire il rispettivo
URL nel browser. In basso a destra, la matita (a sinistra del cestino) apre il
form precompilato; il cestino richiede conferma prima di eliminare. I pulsanti
hanno descrizioni di accessibilità nelle risorse stringa e non attivano il tap
della card. La modifica mantiene l'ID originale e aggiorna in transazione anche
le categorie del link. La rinomina di un canale aggiorna i nomi nei link associati;
la sua eliminazione conserva i link, svuotandone il campo canale (come indicato
nella conferma). I nomi canale duplicati sono rifiutati senza aggiornamenti parziali.
Le operazioni di modifica/eliminazione non richiedono cambiamenti allo schema.

### Navigazione Android

La barra inferiore contiene tre tab: **Link**, **Canali**, **Categorie**.
Ogni tab ha una schermata dedicata, un ViewModel MVI e il proprio FAB
(**+ Link**, **+ Canale**, **+ Categoria**). La selezione del tab sopravvive
alla ricreazione dell'Activity; liste e form restano nei rispettivi ViewModel
quando si cambia tab. L'aggiunta canale non è più nella barra superiore;
resta disponibile anche all'interno del form link, con un ViewModel del form
separato per non confondere gli effetti di selezione con quelli del tab Canali.
Gli screen sono `presentation/link/LinkScreen.kt`, `presentation/channel/ChannelScreen.kt`
e `presentation/category/CategoryScreen.kt` dentro `androidApp/src/main/kotlin/it/linkspockets/`.

La navigazione usa **AndroidX Navigation 3 1.0.0** (`navigation3-runtime` e
`navigation3-ui`) solo nel modulo Android. `presentation/navigation/AppNavigation.kt`
definisce le destinazioni `AppDestination` serializzabili (`NavKey`) e il back stack
salvato con `rememberNavBackStack`; `App.kt` registra le entry e le visualizza con
`NavDisplay`. La barra inferiore deriva la selezione dal back stack, senza un
indice di tab separato. La selezione delle tab non accumula duplicati: Link è
la radice e Indietro da Canali/Categorie torna a Link; da Link il sistema gestisce
l'uscita dall'Activity. Categoria → Link applica il filtro MVI e naviga alla radice.
Le entry delle tre tab mantengono il proprio `SaveableStateHolder` anche quando
non sono visualizzate, conservando per esempio lo scroll. I ViewModel restano
intenzionalmente nello scope dell'Activity per condividere filtri e form fra le tab;
non sono ricreati a ogni navigazione. Le finestre di form e impostazioni restano
`AlertDialog`, non destinazioni del back stack.

Navigation 3 risolve su Android dipendenze Activity 1.12.0 e Lifecycle 2.10.0.
L'app usa `compileSdk 36`, necessario per queste dipendenze; `targetSdk 35`,
`minSdk 24` e i moduli condiviso/iOS restano invariati. Le chiavi usano il plugin
Kotlin Serialization della stessa versione Kotlin già presente.

Il catalogo categorie usa `Categoria.sq`: la migrazione **`4.sqm` (schema v5)**
crea `categoria(nome)` e copia i nomi già usati da link e canali, senza cambiare
i dati originali. La lista osservata unisce il catalogo alle associazioni correnti,
così anche le categorie inserite dai form link/canale compaiono subito.
Il FAB consente di salvare categorie autonome, con nome obbligatorio,
normalizzato tramite trim e univoco (case-sensitive), errori recuperabili e
protezione dai salvataggi duplicati. I form link/canale mantengono gli attuali
campi testuali per assegnare le categorie.

Ogni categoria ha un colore scelto da una palette predefinita: grigio, rosso,
arancione, giallo, verde, verde acqua, blu e viola. Il form **+ Categoria**
consente di sceglierlo. Toccando una card nel tab Categorie si passa al tab Link
con la categoria selezionata come unico filtro, azzerando la ricerca precedente.
La matita permette invece di modificare il colore senza rinominare la categoria.
Le card usano il colore associato come
sfondo, senza campione né nome del colore, con nome e icona matita in contrasto
bianco/nero. Il pulsante matita a destra, allineato verticalmente al nome, apre il form di modifica.
I nomi dei colori restano visibili nel selettore del form. La selezione è
salvata solo con **Salva**; annullamento ed errori non perdono i dati precedenti.
La migrazione **`5.sqm` (schema v6)** aggiunge `categoria.colore` con valore
predefinito `GRAY`, preservando nomi, link e canali. Anche le categorie presenti
solo nei campi di link/canali possono ricevere un colore e vengono materializzate
nel catalogo. Il dominio usa `CategoryEntry` e `CategoryColor` (chiavi stabili);
colori e nomi della palette Android sono risorse in `values/colors.xml` e
`values/strings.xml`. Nelle card link/canale le categorie sono badge con lo
sfondo del colore corrispondente e testo bianco o nero, scelto per il contrasto.
I badge vanno a capo e non intercettano il tap della card; il colore si aggiorna
quando cambia nel catalogo. Il grigio è usato per categorie prive di colore o
finché il catalogo non è caricato. `App.kt` condivide i colori osservati dal
`CategoryViewModel` con le due schermate, senza duplicare la persistenza.
Nei form l'assegnazione delle categorie rimane testuale.

Nel tab Link, una barra di ricerca sopra la lista filtra immediatamente per nome,
URL, canale e categorie (senza distinguere maiuscole/minuscole e ignorando gli
spazi esterni). Il pulsante filtro accanto apre un dialog con selezione multipla
delle categorie presenti nei link; più categorie sono combinate in OR e il
filtro categoria è combinato in AND con la ricerca. Le modifiche nel dialog sono
applicate solo con **Applica**; **Annulla** conserva il filtro precedente.
Il badge sul pulsante mostra il numero di categorie selezionate. In assenza di
risultati si può azzerare ricerca e filtri. `LinkState` conserva query, selezione
e bozza del dialog e deriva la lista visibile senza modificare i dati salvati;
i filtri restano attivi durante aggiornamenti della lista, retry e cambio tab.

Il menu del form link osserva i canali salvati e si aggiorna automaticamente;
caricamento ed errori hanno uno stato dedicato e un retry che conserva il form.
Con **+ Nuovo canale**, `CreateChannelDraftFromLinkUseCase` suggerisce nome e URL
dal dominio del link: `https://www.esempio.it/articolo?q=1` diventa nome
`www.esempio.it` e URL `https://www.esempio.it`. Mantiene schema, sottodominio ed
un'eventuale porta nell'URL, escludendo credenziali, percorso, query e frammento.
Senza URL HTTP/HTTPS interpretabile i campi restano vuoti. I suggerimenti sono
modificabili; annullando si torna al link invariato, salvando si seleziona il
nuovo canale. La categoria del canale resta facoltativa.

Lo spostamento della UI non cambia schema, nome del database o application ID
Android (`it.linkspockets`), mantenendo compatibili i dati delle installazioni esistenti.
Il backup Android è disabilitato. Il database non richiede permessi di rete;
i link vengono aperti dal browser esterno.

## Clean Architecture

- **Domain**: modelli, contratto del repository e use case; nessuna dipendenza
  da Koin, Compose, SQLDelight o presentation. Usa `Flow` di Kotlin Coroutines.
- **Data**: datasource SQLDelight sul dispatcher iniettato; `LinkRepositoryImpl`
  implementa il contratto domain e converte i record del DB in modelli domain.
- **Presentation**: nel modulo Android. Il ViewModel invoca gli use case,
  traduce gli errori e gestisce lo stato. I composable renderizzano e inviano intent.
- **DI**: moduli Koin condivisi per data/domain, moduli Android per driver e ViewModel.

Flusso delle dipendenze: `androidApp → composeApp ← iosApp`.
Validazione e normalizzazione dei campi restano negli use case.

## Dependency injection con Koin

Koin 4.1.1 usa constructor injection:

- `dataModule`: database, datasource e repository singleton; dispatcher qualificato
  con `databaseDispatcherQualifier` e sostituibile nei test.
- `domainModule`: factory degli use case per link, canali e preferenza tema.
- `presentationModule`: registrazione di `LinkViewModel`, `ChannelViewModel` e
  `SettingsViewModel` con la DSL `viewModel`; gli use case sono iniettati nei costruttori.
- `androidModule(context)`: singleton del driver SQLite e di `ThemeRepository`,
  con application context; il driver viene chiuso alla chiusura del container.
- `initKoin` viene chiamato una sola volta in `Application.onCreate`.

La UI recupera il ViewModel tramite il `ViewModelStore` della schermata:

```kotlin
val viewModel: LinkViewModel = koinViewModel()
val channelViewModel: ChannelViewModel = koinViewModel()
val settingsViewModel: SettingsViewModel = koinViewModel()
LinkRoute(viewModel, channelViewModel) {
    settingsViewModel.dispatch(SettingsIntent.Open)
}
```

Domain e ViewModel non usano le API Koin internamente.

## Presentation MVI

```text
LinkScreen → LinkIntent → LinkViewModel → use case
                              ↓
                         LinkState → LinkScreen
                              ↓
                         LinkEffect → LinkRoute
```

- `LinkState`: fonte unica di verità, esposta come `StateFlow` di sola lettura;
  contiene lista, caricamento, errore di lettura, form e conferma di eliminazione.
- `LinkIntent`: azioni dell'utente, comprese modifica dei campi, salvataggio,
  conferma/annullamento dell'eliminazione, apertura link e retry.
- `LinkViewModel`: estende `BaseEffectViewModel<LinkIntent, LinkState, LinkEffect>`
  e implementa `onAction`. Stato ed effetti sono gestiti dalla base tramite
  `updateState` ed `emitEffect`, senza flow o canali duplicati nel ViewModel.
  La UI invia intent con `dispatch`, eseguito su `Dispatchers.Main.immediate`;
  il datasource continua a eseguire le query sul proprio dispatcher.
  `viewModelScope` cancella le operazioni quando il ViewModel viene rimosso.
  Il form sopravvive alle rotazioni, ma non alla terminazione del processo.
- `LinkEffect`: snackbar e apertura URL one-shot, trasmessi tramite un `Channel`
  buffered a un solo consumer. Gli effetti non ancora consumati restano in coda
  finché il ViewModel è vivo; non sono persistiti.
- `LinkRoute`: raccoglie lo stato con `collectAsStateWithLifecycle` e consuma
  il flow `effect` della base quando il lifecycle è almeno `STARTED`.
  La base chiude il canale degli effetti in `onCleared`.
- `LinkScreen`: stateless salvo lo stato visivo di scorrimento dei composable.

Durante salvataggio/eliminazione, tap duplicati e dismiss vengono ignorati.
Gli errori conservano il form o la conferma di eliminazione e consentono il retry.

## Build e avvio Android

Requisiti: JDK **17**, Android SDK 36 (e SDK 35 per il modulo condiviso) e Android Studio. Impostare JDK 17 come
Gradle JDK: Gradle 8.11.1 non è compatibile con JDK 25.

1. Aprire la cartella principale in Android Studio.
2. Configurare l'SDK tramite `local.properties` (non versionato) o `ANDROID_HOME`.
3. Sincronizzare Gradle ed eseguire il modulo **`androidApp`** su dispositivo/emulatore
   Android 7.0 o successivo (API 24).

Da terminale su macOS:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :androidApp:assembleDebug
# Con dispositivo/emulatore già collegato:
./gradlew :androidApp:installDebug
```

APK: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.
`composeApp` è una libreria e non ha più task `installDebug`.

## Framework e schermata iOS

Requisiti: JDK **17** e Xcode completo, con SDK iOS e toolchain selezionato
tramite `xcode-select` (le sole Command Line Tools non bastano).

```bash
# Framework per simulatore Apple Silicon:
./gradlew :iosApp:linkDebugFrameworkIosSimulatorArm64
# Framework per dispositivo:
./gradlew :iosApp:linkDebugFrameworkIosArm64
```

Il framework si trova in
`iosApp/build/bin/iosSimulatorArm64/debugFramework/LinksPockets.framework`
(o `iosArm64` per dispositivo). Da Swift il controller è accessibile con:

```swift
import LinksPockets

let controller = MainViewControllerKt.MainViewController()
```

Non è incluso un progetto Xcode eseguibile: il modulo `:iosApp` produce un framework,
non un bundle `.app`. Per visualizzare la schermata serve un'app host iOS che
usi il controller come root view controller o tramite `UIViewControllerRepresentable`.
Per integrarlo in una build phase Xcode usare
`./gradlew :iosApp:embedAndSignAppleFrameworkForXcode` dalla root del repository.

## Test

```bash
# Domain e persistenza SQLite della libreria condivisa:
./gradlew :composeApp:jvmTest
# MVI e wiring Koin dell'app Android (test locali JVM):
./gradlew :androidApp:testDebugUnitTest
```

I test domain usano un repository fake. I test SQLite verificano inserimento,
mapping, ordinamento, eliminazione e persistenza dopo la riapertura del database.
Il target JVM della libreria serve per questi test, non è un'app desktop.

I test MVI verificano caricamento/retry, validazione, salvataggio, eliminazione,
blocchi durante le operazioni, effetti one-shot e cancellazione dell'osservazione.
I test DI verificano il grafo Koin completo, l'iniezione di repository/dispatcher
sostitutivi e la chiusura del driver. Usano `koinApplication` isolato, senza contesto globale.

## Evoluzione dello schema

Per modifiche successive al primo rilascio, aggiungere migrazioni SQLDelight `.sqm`
accanto a `Link.sq`, anziché modificare soltanto il `CREATE TABLE`, per conservare
correttamente i dati già presenti sui dispositivi.
