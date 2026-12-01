# Acceso UTCJ — Control de acceso con QR firmado para campus

App Android nativa para controlar el acceso de alumnos a la **Universidad Tecnológica de Ciudad Juárez (UTCJ)** con un **QR temporal firmado** que genera el teléfono del alumno y escanea el guardia (o la cámara del kiosco). Incluye bitácora auditable, aprobación por el guardia, funcionamiento sin conexión y un panel administrativo adaptable a teléfono, tableta y kiosco.

> Desde la **v1.2.0** ya no hay reconocimiento facial ni huella: no se capturan rostros ni biometría de ningún tipo. La marca es configurable (*white-label*): ver [Cambiar la marca](#cambiar-la-marca-white-label).

## Capturas de pantalla

Generadas con Roborazzi (Robolectric, sin emulador) y datos ficticios — ver [TESTING.md](TESTING.md#4-capturas-de-pantalla-roborazzi).

| Bienvenida | Selección de rol | Registro: datos | Registro: aviso de privacidad |
|---|---|---|---|
| ![](docs/screenshots/01-onboarding.png) | ![](docs/screenshots/02-seleccion-de-rol.png) | ![](docs/screenshots/03b-registro-datos.png) | ![](docs/screenshots/03-registro-consentimiento.png) |

| Alumno: credencial | Alumno: código de acceso | Alumno: código de registro (pendiente) | Alumno: código de noche |
|---|---|---|---|
| ![](docs/screenshots/04-alumno-credencial.png) | ![](docs/screenshots/04b-alumno-codigo-acceso.png) | ![](docs/screenshots/04c-alumno-codigo-registro.png) | ![](docs/screenshots/04d-alumno-codigo-noche.png) |

| Alumno: Noticias UTCJ | Alumno: noticias guardadas (sin red) | Alumno: Avisos | Alumno: Perfil |
|---|---|---|---|
| ![](docs/screenshots/17-alumno-noticias.png) | ![](docs/screenshots/17b-alumno-noticias-guardadas.png) | ![](docs/screenshots/18-alumno-avisos.png) | ![](docs/screenshots/19-alumno-perfil.png) |

| Guardia: escáner | Guardia: aprobar registro (sin foto) | Guardia: tomar foto | Guardia: aprobar con foto |
|---|---|---|---|
| ![](docs/screenshots/13-guardia-escaner.png) | ![](docs/screenshots/16-guardia-aprobar-registro.png) | ![](docs/screenshots/20-guardia-tomar-foto.png) | ![](docs/screenshots/16b-guardia-aprobar-con-foto.png) |

| Guardia: revisar foto | Alumno: credencial sin foto | Alumno: aviso actualizado |
|---|---|---|
| ![](docs/screenshots/20b-guardia-revisar-foto.png) | ![](docs/screenshots/04f-alumno-credencial-sin-foto.png) | ![](docs/screenshots/21-alumno-aviso-actualizado.png) |

Las fotos de las capturas son retratos ilustrados, nunca fotos de personas reales.

| Guardia: acceso permitido | Guardia: acceso denegado |
|---|---|
| ![](docs/screenshots/14-guardia-acceso-permitido.png) | ![](docs/screenshots/15-guardia-acceso-denegado.png) |

| Kiosco en espera (horizontal) | Kiosco: permitido | Kiosco: denegado |
|---|---|---|
| ![](docs/screenshots/05-kiosco-espera.png) | ![](docs/screenshots/06-kiosco-acceso-permitido.png) | ![](docs/screenshots/07-kiosco-acceso-denegado.png) |

| Inicio de sesión del guardia | Bloqueo por intentos | Panel (teléfono) | Panel (modo oscuro) |
|---|---|---|---|
| ![](docs/screenshots/08-guardia-inicio-de-sesion.png) | ![](docs/screenshots/08b-guardia-bloqueo.png) | ![](docs/screenshots/09-panel-inicio-telefono.png) | ![](docs/screenshots/09c-panel-inicio-oscuro.png) |

| Panel en tableta (cajón permanente) |
|---|
| ![](docs/screenshots/09b-panel-inicio-tableta.png) |

| Alumnos | Bitácora | Configuración | Rol (oscuro) |
|---|---|---|---|
| ![](docs/screenshots/10-panel-alumnos.png) | ![](docs/screenshots/11-panel-bitacora.png) | ![](docs/screenshots/12-panel-configuracion.png) | ![](docs/screenshots/02b-seleccion-de-rol-oscuro.png) |

## Cómo funciona

**Alumno (su propio teléfono)**
1. **Soy alumno** → Datos (nombre, matrícula, carrera/grupo, correo opcional) → Aviso de privacidad → *Acepto y generar mi QR*.
2. El teléfono crea un par de llaves **EC P-256 en el Android Keystore** (la privada nunca sale del teléfono) y muestra su **QR de registro**: «Pendiente: muéstrale este QR al guardia para activar tu acceso».
3. Una vez aprobado, en **Mi acceso → QR de acceso** aparece un QR firmado que **se renueva solo** con un anillo de cuenta regresiva (vigencia **1 min** por defecto; 30 s / 1 / 2 / 5 min). El brillo sube al máximo mientras se muestra.
4. Lo muestra en caseta (al guardia o a la cámara del kiosco). Cada QR sirve **una sola vez**.

**Guardia (otro teléfono o tableta)**
1. Panel → **Aprobar** → *Escanear QR* (o pestaña **Escanear**) → escanea el QR de registro del alumno.
2. Revisa la tarjeta (nombre, matrícula, carrera, correo, estatus institucional) y su credencial → **Aprobar acceso** / *Rechazar*. Si el CSV dice BAJA o SUSPENDIDO, no se puede aprobar.
3. En la entrada: pestaña **Escanear** → escanea el QR de acceso → tarjeta del alumno con iniciales, nombre, matrícula, carrera, estatus, hora y **Acceso permitido** (verde) o **Acceso denegado** (rojo) con el motivo exacto.
4. **Registrar entrada** (o *No permitir*). En **Modo kiosco** la cámara frontal escanea y registra sola. Todo escaneo queda en la bitácora (método QR, resultado, motivo, guardia).

## Características

| Área | Qué hace |
|---|---|
| Diseño | Sistema de diseño propio (Material 3): tema claro/oscuro/sistema, Bricolage Grotesque + Atkinson Hyperlegible incluidas (sin internet), componentes reutilizables, movimiento reducido respetado, textos 100 % en español |
| Primer uso | *Splash* con la API AndroidX SplashScreen que continúa en una bienvenida animada (logo, nombre, lema y progreso) y navega sola, 3 páginas de bienvenida y selección de rol con tarjetas ilustradas |
| Alumno | Asistente **Datos → Aviso de privacidad → Listo**; **Mi acceso** con pestañas *QR de acceso* (cuenta regresiva, vigencia elegible, brillo máximo) y *QR de registro*; **Eliminar mis datos** (borra también la llave del Keystore) |
| QR firmado | `UTCJA1.matrícula.emitido.expira.nonce.firma` con **ECDSA P-256 / SHA-256**; el guardia verifica firma con la llave pública guardada al aprobar, vigencia (±30 s de tolerancia de reloj), vigencia máxima, **nonce de un solo uso**, estatus y horario — todo **sin conexión** |
| Kiosco | Horizontal por defecto, inmersivo y siempre encendido; cámara frontal con recuadro y línea animada; resultado a pantalla completa verde/rojo con nombre, matrícula, iniciales, hora y motivo; **Llamar al guardia** (crea una incidencia); regreso automático (10 s por defecto) |
| Guardia | Contraseña PBKDF2-HMAC-SHA256 (sal aleatoria, 120 000 iteraciones); bloqueo de 5 min tras 5 intentos con cuenta regresiva; salir del kiosco exige contraseña; **Entrada manual** con motivo como respaldo |
| Panel administrativo | Navegación adaptable (barra inferior *Inicio · Escanear · Aprobar · Bitácora · Más*, riel o cajón en tableta). Tablero con KPI y gráficas, **Escanear QR**, **Aprobaciones**, **Alumnos** («QR registrado» / «Sin QR»), **Bitácora** (CSV y PDF), **Visitantes**, **Incidencias**, **Configuración** (vigencia máxima del QR, horario, kiosco, CSV, tema) |
| Privacidad | Sin fotos ni biometría; solo datos personales y una llave **pública**; consentimiento versionado (2.0.0); aprobación obligatoria; bitácora de solo lectura |
| Sin conexión | Todo funciona sin red; indicador *En línea / Sin conexión / Sincronizando / Pendientes: N*; cola WorkManager sin duplicados |
| Estatus institucional | CSV (muestra en `assets/` + importación); BAJA/SUSPENDIDO = sin acceso ni aprobación, y volver a registrarse **no** restablece ese estatus |

## Requisitos

- Android Studio Hedgehog (2023.1.1) o más reciente
- JDK 17
- Android SDK 34
- Para el flujo completo: **dos teléfonos** (alumno y guardia) o un teléfono + tableta de kiosco, con cámara
- minSdk 26 (Android 8.0)

## Compilar y ejecutar

```bash
git clone https://github.com/daniprogramming1/utcj-acceso-facial.git
cd utcj-acceso-facial
cp local.properties.example local.properties   # ajusta sdk.dir (Android Studio lo crea solo)
./gradlew assembleDebug                        # APK en app/build/outputs/apk/debug/
./gradlew installDebug                         # instala en el dispositivo conectado
./gradlew testDebugUnitTest                    # pruebas unitarias + render de capturas
./gradlew recordRoborazziDebug                 # regenera docs/screenshots/*.png
```

O ábrelo en Android Studio → *Open* → selecciona la carpeta → espera el **Gradle Sync** → *Run ▶*.

### Primer uso
1. **Teléfono del guardia**: bienvenida (o *Omitir*) → **Personal de seguridad** → nombre de la caseta y contraseña (mínimo 6 caracteres). El CSV de muestra (`app/src/main/assets/students_status.csv`) se importa automáticamente.
2. **Teléfono del alumno**: **Soy alumno** → Datos → Aviso de privacidad → aparece el QR de registro.
3. Guardia: Panel → **Aprobar** → *Escanear QR* → escanea el QR de registro → **Aprobar acceso**.
4. Alumno: *Ya me aprobaron* → **QR de acceso**. Guardia: pestaña **Escanear** (o **Modo kiosco**) → escanea → tarjeta del alumno → **Registrar entrada**.

### Actualizar desde la v1.1.x
No hace falta desinstalar: la base de datos migra sola (v1 → v2) conservando alumnos, bitácora, visitantes e incidencias, y se eliminan las plantillas faciales. Los alumnos ya registrados aparecen como **«Sin QR»**: deben abrir *Soy alumno* en su teléfono, volver a registrarse y mostrar su QR de registro al guardia para ligar su llave.

## Firebase: red de casetas (opcional)

La app funciona 100 % sin conexión. Con Firebase, las casetas forman una red: lo que aprueba la caseta Norte entra por la Sur segundos después, y la bitácora, los visitantes y las incidencias quedan en un solo lugar.

### Qué se comparte

| Colección | Qué guarda | Sentido |
|---|---|---|
| `students/{matricula}` | Estatus, aprobación y **llave pública** del alumno | Ida y vuelta, en tiempo real. Gana el cambio más reciente (`updatedAtMs`) |
| `fotos/{matricula}` | Foto de credencial (JPEG 360×480, ~50 KB, en un Blob) o lápida | La sube la caseta que la toma; la leen los guardias y el propio alumno. Gana la más reciente |
| `access_events/{syncKey}` | Bitácora de entradas | Solo subida (idempotente) |
| `visitors/{uid}_{id}`, `incidents/{uid}_{id}` | Copia central de visitantes e incidencias | Solo subida |
| `casetas/{uid}` | Alta de cada caseta: `{ nombre, activa }` | Solo se escribe desde la consola |

| `cuentas_prueba/{correo}` | `{ matricula }`: liga a mano una cuenta Microsoft con una matrícula | Solo se escribe desde la consola |

El teléfono del alumno **nunca escribe** en Firestore: su registro lo sube la caseta que aprueba su QR. Si el alumno conecta su cuenta Microsoft, solo puede **leer** su propio documento (ver abajo). Una baja de datos deja en la nube solo una «lápida» con la matrícula y la hora.

### Cuenta institucional del alumno (Microsoft)

En *Mi acceso*, la tarjeta **Tu cuenta UTCJ** deja entrar con Microsoft. La matrícula sale del correo verificado: `al` + matrícula + `@utcj.edu.mx` (`InstitutionalEmail`, igual que `ownsMatricula()` en `firestore.rules`). Con la cuenta conectada:

- El pase se activa solo cuando la caseta lo aprueba **con la llave de ese teléfono**; si lo aprobaron con otro teléfono, se le pide registrarse de nuevo.
- Ve al momento si lo rechazan, lo suspenden o se borraron sus datos.
- No puede escribir nada: aprobar sigue siendo en persona. El pase y el QR funcionan igual sin cuenta y sin internet.

La sesión usa una instancia de Firebase aparte («alumno»), así no interfiere con la de una caseta en el mismo teléfono.

**Configurarlo:**
1. **Microsoft Entra → Registros de aplicaciones → Nuevo registro.** Tipos de cuenta: *cualquier directorio organizativo y cuentas personales* (para pruebas). URI de redirección *Web*: `https://verificaciondematricula.firebaseapp.com/__/auth/handler`. Crea un secreto de cliente.
2. **Firebase → Authentication → Método de acceso → Microsoft:** pega el ID de aplicación y el secreto.
3. **Huellas SHA** de cada certificado de firma en la app Android de Firebase (la de debug ya está registrada).
4. **Producción:** cambia `BrandConfig.MICROSOFT_TENANT` de `common` al ID de tenant de la UTCJ, y pide a TI que registre la app en su Entra (o que autorice la de prueba).

**Probar con una cuenta personal:** crea en Firestore `cuentas_prueba/<tu correo en minúsculas>` con `matricula` = la matrícula del pase que quieres ver.

### Configurarlo (una vez)

1. Crea un proyecto en [Firebase Console](https://console.firebase.google.com/) y registra **dos** apps Android: `edu.utcj.acceso` (release) y `edu.utcj.acceso.debug` (debug).
2. **Authentication → Método de acceso → Anónimo**: actívalo. Cada caseta obtiene así una identidad sin contraseñas en la app.
3. **Firestore Database → Crear base de datos** en modo producción (región sugerida: `us-south1` o `nam5`).
4. Publica las reglas del repositorio. Sin ellas nadie puede leer ni escribir:
   ```bash
   npm install -g firebase-tools
   firebase login
   firebase use --add          # elige tu proyecto
   firebase deploy --only firestore:rules
   ```
   (O copia `firestore.rules` en Firestore → Reglas → Publicar.)
5. Descarga `google-services.json` (incluye ambas apps) a `app/`. Está en `.gitignore`: **no lo subas**. Sincroniza Gradle y compila.

### Dar de alta cada caseta

1. En el teléfono o tableta de la caseta, entra como guardia: **Configuración → Red de casetas** muestra *Falta dar de alta esta caseta* y su **ID**. Toca *Copiar ID*.
2. En Firestore, crea el documento `casetas/<ese ID>` con los campos `nombre` (string, p. ej. `Caseta Norte`) y `activa` (boolean, `true`).
3. En la caseta, toca *Ya la dieron de alta*. Debe decir **Conectada como «Caseta Norte»** y sube sola lo que tenía pendiente.

Para dar de baja una caseta (teléfono perdido), cambia `activa` a `false`: deja de leer y escribir al instante.

### Publicar un aviso para los alumnos

En Firestore, crea un documento en la colección `avisos` (el ID puede ser automático):

| Campo | Tipo | Ejemplo |
|---|---|---|
| `titulo` | string (≤ 120) | `Suspensión de clases por viento` |
| `texto` | string | `No habrá clases presenciales el viernes.` |
| `tipo` | string: `general`, `urgente` o `evento` | `urgente` |
| `enlace` | string `https://…` (opcional) | `https://www.utcj.edu.mx/avisos/` |
| `publicadoEn` | timestamp | hoy |

Aparece en la pestaña **Avisos** de los alumnos con sesión al abrir la app (no hay notificación push: requiere el plan Blaze). Borrar el documento lo quita de todos los teléfonos. Las noticias, en cambio, salen solas del sitio `utcj.edu.mx` (API de WordPress).

### Cómo funciona

- `CasetaLink` inicia la sesión anónima y lee `casetas/{uid}`. Sin red usa la copia local de Firestore.
- `CasetaOutbox` anota en `sync_queue` cada cambio hecho por un guardia; `SyncWorker` lo sube cuando hay red (alumnos con una transacción que solo escribe si es más nuevo).
- `StudentRemoteSync` escucha `students` mientras la caseta esté conectada, con un cursor en la hora del servidor (`serverUpdatedAt`), y aplica a Room con la misma regla. Lo que llega nunca se vuelve a subir.
- Las reglas exigen caseta activa, `deviceUid == request.auth.uid`, `serverUpdatedAt == request.time` y, en alumnos, que `updatedAtMs` crezca.

Sin `google-services.json`, la app compila igual, la tarjeta dice *Esta caseta trabaja sola* y el worker marca los eventos como sincronizados localmente.

## Estructura

```
app/src/main/java/edu/utcj/acceso/
  AccesoApp.kt, MainActivity.kt
  di/              Hilt: AppModule, DatabaseModule, SecurityModule, QrModule
  domain/qr        QrCodec (formato), QrCrypto (firma/verificación ECDSA), AccessDecision (reglas del guardia)
  data/qr          AndroidKeystoreQrKeyStore (llave del alumno), QrAccessService (verificación + nonces + bitácora)
  data/local       Room: entidades, DAOs (incl. UsedNonceDao), AppDatabase + migraciones, Converters
  data/remote      FirestoreDataSource, CasetaLink (alta de la caseta), StudentRemoteMapper, StudentStatusCsvDataSource
  data/repository  Student, AccessLog, Auth, Sync, Settings, Visitor, Incident
  data/security    PasswordHasher, GuardAuthManager, SecurePrefs, KeyValueStore
  data/sync        SyncWorker, SyncQueue, CasetaOutbox (qué compartir), StudentRemoteSync (qué llega)
  domain/model     Student, AccessEvent, Visitor, Incident, ConsentRecord, GuardSession
  domain/analytics DashboardCalculator, AlertsEngine
  domain/validation RegistrationValidator
  data/export      PdfReportBuilder (reporte PDF con marca)
  brand/           BrandConfig
  ui/theme         Color, Type, Shape, Spacing, Motion, Theme
  ui/components    Botones, tarjetas, chips, gráficas, QrScanner (CameraX + ML Kit), Illustrations…
  ui/scan          Escáner del panel: ScanViewModel, ScanSection, tarjetas de alumno/registro
  ui/              onboarding, role, student, guard, kiosk, admin (AdminShell + secciones), navigation
  util/            WindowSizeClass, TimeUtil, ScreenBrightness, Initials, AppResult
```

Más detalles en [ARCHITECTURE.md](ARCHITECTURE.md). Guía de pruebas (incluido el plan con dos teléfonos) en [TESTING.md](TESTING.md).

## Cambiar la marca (white-label)

Todo lo visible de la marca vive en un solo lugar:

1. **`app/src/main/java/edu/utcj/acceso/brand/BrandConfig.kt`**: `APP_NAME`, `INSTITUTION_NAME`, `INSTITUTION_SHORT`, `TAGLINE`, `SUPPORT_EMAIL`, `SUPPORT_WEBSITE`, `SECURITY_DESK_LABEL`, `TIME_ZONE_ID` y la paleta `BrandPalette` (primario, secundario, acento, azul marino). El tema claro/oscuro, el kiosco, el PDF y las ilustraciones se derivan de ahí.
2. **Logo**: reemplaza `res/drawable/ic_brand_logo.xml` (vector; o apunta `BrandConfig.logoRes` a otro recurso).
3. **Ícono del launcher**: `res/drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml` y `ic_launcher_monochrome.xml` (ícono temático de Android 13).
4. **Splash y colores XML**: `res/values/colors.xml` (`brand_primary`, `window_background_*`, `splash_background`) y `res/values/themes.xml`; la bienvenida en Compose está en `ui/splash/SplashScreen.kt`.
5. **Nombre en el launcher**: `app_name` en `res/values/strings.xml`.
6. **Paquete** (opcional, para publicar otra app): `namespace`/`applicationId` en `app/build.gradle.kts`.
7. Ejecuta `./gradlew recordRoborazziDebug` para regenerar las capturas con la nueva marca.

> `SUPPORT_EMAIL` (`soporte.acceso@utcj.edu.mx`) y el logo angular son **provisionales**: confírmalos/reemplázalos por los oficiales antes de distribuir.

## Limitaciones conocidas

- **Llave por teléfono**: la llave privada vive en el Keystore del teléfono del alumno y no se puede exportar. Si cambia de teléfono, borra datos o desinstala, debe registrarse de nuevo y mostrar el nuevo QR de registro al guardia (la aprobación reemplaza la llave anterior).
- **Aprobación local sin Firebase**: sin la red de casetas, cada dispositivo guarda sus propias aprobaciones y el alumno debe aprobarse en cada uno. Con Firebase se comparten (ver arriba).
- **Nonces por caseta**: la lista anti-repetición no se comparte. Un mismo QR podría usarse en dos casetas distintas dentro de su vigencia (60 s); dentro de una misma caseta, no.
- **Salida de visitantes**: se registra en la caseta por la que entraron; las demás ven la copia en Firestore, pero no la marcan.
- **Aprobación en el teléfono del alumno**: se entera por su cuenta UTCJ (Microsoft). Sin ella, sigue mostrando su código de registro hasta conectarla.
- **Fotos sin Cloud Storage**: el proyecto no usa el plan de pago de Firebase, así que la foto va en Firestore (`fotos/`). Otra caseta la baja la primera vez que escanea a ese alumno; sin internet ve sus iniciales.
- **Relojes**: la vigencia depende de la hora de ambos teléfonos; se toleran ±30 s. Un teléfono con la hora muy desfasada verá «QR vencido» o «Hora del QR inválida».
- **Capturas de pantalla**: un QR copiado sirve hasta que vence o se usa una vez en ese dispositivo; por eso la vigencia es corta y el guardia puede limitar la máxima (5 min por defecto).
- La app no reemplaza un control de acceso físico certificado.

## Privacidad

- **Foto de credencial** (aviso de privacidad 3.0.0): la toma el guardia al aprobar, con la cámara trasera y una guía 3:4. Se guarda en el almacenamiento interno de la app de cada caseta (nunca en la galería) y en Firestore `fotos/{matricula}`. Solo sirve para que el guardia compare la cara del alumno: no hay reconocimiento facial ni otros datos biométricos. El alumno la ve en su credencial y no puede cambiarla.
- La foto se conserva mientras el alumno tenga registro; «Eliminar datos del alumno» en una caseta la borra de esa caseta y de la nube (queda una lápida sin imagen).
- El escáner de QR no guarda imágenes: los cuadros existen solo en memoria.
- El guardia guarda: nombre, matrícula, carrera, correo (opcional), foto, versión del consentimiento y la **llave pública** del alumno.
- Cuando cambia el aviso de privacidad, el alumno ya registrado debe aceptarlo de nuevo antes de volver a usar su credencial.
- Respaldo en la nube (`allowBackup`) desactivado; preferencias y base de datos excluidas de backup/transferencia.
- «Eliminar mis datos» borra del teléfono del alumno su registro, su foto y su llave del Keystore (la bitácora se conserva por seguridad institucional). Para borrar la foto de las casetas y la nube, el alumno lo pide en caseta.
- Volver a registrarse no reinicia un estatus BAJA/SUSPENDIDO a PENDIENTE.

## Licencias de terceros

- Tipografías **Bricolage Grotesque** y **Atkinson Hyperlegible** — SIL Open Font License 1.1 (`docs/licenses/BricolageGrotesque-OFL.txt`, `docs/licenses/AtkinsonHyperlegible-OFL.txt`).
