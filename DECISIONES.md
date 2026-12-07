# DECISIONES

Una línea por decisión: qué se decidió y por qué.

| Fecha | Decisión | Por qué |
|---|---|---|
| 2026-11-18 | Evolucionar Acceso UTCJ en vez de reescribirla | El núcleo de QR firmado, offline y seguridad ya está probado |
| 2026-11-18 | Seguir en Android nativo (Compose) | Cámara, kiosco y funcionamiento sin red son el corazón del producto |
| 2026-11-18 | Idea firma: «Pase vivo» | Es memorable y además frena el uso de capturas del QR |
| 2026-11-18 | Dirección visual «Atardecer de frontera» | Cálida y local sin perder confianza; la «Señalética» se sentía fría y genérica |
| 2026-11-18 | Bricolage Grotesque + Atkinson Hyperlegible reemplazan a Plus Jakarta Sans | Display con carácter y lectura pensada para leerse al sol |
| 2026-11-18 | No reorganizar carpetas por feature | Movería más de 100 archivos sin valor para el usuario; lo nuevo va en `ui/<feature>` |
| 2026-11-18 | La vigencia del QR la decide seguridad, no el alumno | Si el alumno puede elegir, siempre elegirá la máxima |
| 2026-11-18 | El kiosco no muestra el motivo del rechazo | Privacidad frente a la fila; el motivo se ve en el teléfono del guardia |
| 2026-11-18 | Robolectric 4.11.1 → 4.12.2 (solo pruebas) | 4.11 no trae el runtime de gráficos para Windows: las capturas y `GuardFlowTest` no podían correr en esta máquina |
| 2026-11-18 | Bricolage como fuente variable con `@OptIn(ExperimentalTextApi)` | Un solo TTF (408 KB) cubre todos los pesos y tamaños ópticos; la API es estable desde Compose 1.7 |
| 2026-11-18 | La selección del modo del pase usa terracota (primaryContainer) | El color protagonista debe marcar el foco; el teal queda como acento institucional |
| 2026-11-18 | `GuardFlowTest` calcula el horario con la zona de Juárez | Usaba la zona por defecto de la JVM y podía caer «Fuera de horario» según dónde corriera |
| 2026-11-19 | Permitido se registra al cerrar una ventana de 5 s, no antes | La bitácora es solo de alta: «deshacer» no puede borrar un evento, así que se escribe cuando ya no se puede objetar |
| 2026-11-19 | El siguiente QR confirma la entrada en espera y la cámara sigue activa | En hora pico el guardia no debería tocar nada entre alumno y alumno |
| 2026-11-19 | Todos los permitidos usan la ventana; no hay categoría de «dudosos» | `AccessDecider` solo devuelve permitido/denegado; inventar una zona gris sería adivinar. Se puede agregar si seguridad la pide |
| 2026-11-19 | El kiosco muestra motivos del código (vencido, ya usado…) pero oculta los personales (baja, pendiente…) | Los primeros los resuelve el alumno solo; los segundos son privados frente a la fila |
| 2026-11-19 | Nombre corto = primer nombre + inicial de la siguiente palabra | En nombres de 3 palabras no se sabe dónde empieza el apellido; cualquier inicial protege igual |
| 2026-11-19 | Vibración con `performHapticFeedback` (CONFIRM/REJECT), sin permiso VIBRATE | Patrones distintos sin pedir permisos nuevos |
| 2026-11-19 | Un solo ajuste «Sonido de confirmación» para panel y kiosco | Misma decisión de la caseta; se conserva la clave `kiosk_sound` para no perder la preferencia |
| 2026-11-19 | Bitácora: filtros en un panel inferior; el motivo en su propia línea; rechazos seguidos (mismo alumno y motivo) en una sola fila | Las dos filas de chips se salían de la pantalla y el motivo, lo más importante de un rechazo, se cortaba |
| 2026-11-19 | KPI «Visitantes dentro» en lugar de «Tiempo promedio»; el promedio pasa a Modo evaluación | La app no registra salidas de alumnos, así que «alumnos dentro» no se puede calcular con honestidad; los visitantes sí tienen salida |
| 2026-11-19 | Carrera de una lista (`BrandConfig.CARRERAS`) + grupo validado; «Otra carrera…» como respaldo | Datos consistentes con el CSV; la lista sale de los datos del proyecto y la debe confirmar Servicios Escolares |
| 2026-11-19 | La matrícula sigue aceptando letras; el teclado numérico depende de `BrandConfig.MATRICULA_NUMERIC` | La app es white-label y otras escuelas usan letras; la UTCJ usa 8 dígitos |
| 2026-11-19 | Validación en vivo, salvo «demasiado corta» (solo al continuar) | Avisar a tiempo sin regañar a quien sigue escribiendo |
| 2026-11-19 | «QR de registro» se oculta si el pase está activo o si el alumno tocó «Ya me aprobaron»; queda un enlace | El teléfono del alumno nunca se entera de la aprobación del guardia: la marca local es la única señal |
| 2026-11-19 | Los textos se quedan en el código (no `strings.xml`) | Decisión del usuario: 521 textos en una app solo en español; alto riesgo y poco valor hoy |
| 2026-11-19 | El contraste se verifica con una prueba (`ContrastTest`), no a ojo | Encontró un fallo real (franja del tema oscuro 2.28:1) que las capturas no hacían evidente |
| 2026-11-19 | KPI con ícono arriba y etiqueta debajo | Con texto grande, ícono + etiqueta en la misma fila partía las palabras |
| 2026-11-19 | El logotipo (teal/azul) no se cambia; solo el fondo del ícono del lanzador | Es la marca institucional de la UTCJ; recolorearla no le toca a la app |
| 2026-11-19 | Lema «Tu pase de entrada, sin filas ni papeles.» | El anterior («inteligente, rápido y privado») era relleno genérico que CLAUDE.md §3 prohíbe |
| 2026-11-19 | Figma: se actualizaron variables y estilos, no la distribución de cada pantalla | Cambia toda la piel en dos llamadas; rehacer cada layout es un trabajo aparte |
| 2026-11-23 | Firebase sincroniza alumnos entre casetas en ambos sentidos; bitácora, visitantes e incidentes solo suben | Lo que traba la fila es aprobar en cada caseta; lo demás solo necesita un registro central |
| 2026-11-23 | Cada caseta entra con Auth anónima y un admin la da de alta en `casetas/{uid}` | Sin contraseñas en la app, y quien extraiga la configuración no puede aprobarse a sí mismo |
| 2026-11-23 | Conflictos: gana el `updatedAtMs` mayor; el cursor de lectura usa la hora del servidor | Es simple y predecible; un reloj atrasado no esconde cambios de otras casetas |
| 2026-11-23 | Las filas sembradas por CSV quedan con `updatedAtMs = 0` | Una caseta nueva nunca pisa aprobaciones ni llaves que ya están en la nube |
| 2026-11-23 | Las bajas de alumno son lápidas (matrícula + hora), no borrados | Así se propagan a las demás casetas sin dejar datos personales en la nube |
| 2026-11-23 | El teléfono del alumno nunca usa Firestore | Lo sube la caseta que lo aprueba; así las reglas no tienen que confiar en alumnos |
| 2026-11-23 | El módulo `server/` (Ktor + PostgreSQL) queda intacto y sin commit | Decisión del usuario: se evalúa después |
| 2026-11-25 | El alumno entra con su cuenta Microsoft institucional (`al` + matrícula + `@utcj.edu.mx`) y solo LEE su propio estatus | Se entera al instante de aprobaciones y suspensiones sin poder escribir nada: aprobar sigue siendo en persona |
| 2026-11-25 | La matrícula sale del correo verificado por Microsoft, no la escribe el alumno | Nadie puede consultar el pase de otro; las reglas hacen la misma cuenta en el servidor |
| 2026-11-25 | `cuentas_prueba/{correo}` liga a mano una cuenta con una matrícula | Permite probar con cuentas personales y atender correos fuera del formato |
| 2026-11-25 | La sesión del alumno usa una instancia de Firebase aparte («alumno») | En un teléfono que también es caseta, entrar como alumno no rompe la sesión anónima de la caseta |
| 2026-11-25 | Si la nube dice «aprobado» con la llave de este teléfono, el pase se activa solo | Sustituye al botón «Ya me aprobaron» para quien conecta su cuenta; si la llave no coincide, se le pide registrarse de nuevo |
| 2026-11-25 | Tenant `common` mientras se prueba; en producción, el ID de tenant de la UTCJ | Con `common` entran cuentas personales; el tenant institucional limita la entrada a cuentas de la UTCJ |
| 2026-11-25 | Rediseño v3: estructura de credencial digital universitaria con identidad oficial UTCJ; reemplaza «Atardecer de frontera» | Decisión del usuario: que la app se reconozca como institucional |
| 2026-11-25 | Sin plan Blaze: la foto irá comprimida dentro de Firestore y los avisos solo dentro de la app (sin push) | Storage y Cloud Functions exigen tarjeta; el volumen cabe en Firestore (≤ 1 MB por documento) |
| 2026-11-25 | Se conserva un «Pase vivo» discreto en el reverso de la credencial | Es defensa contra capturas, no solo decoración |
| 2026-11-25 | Colores oficiales del SVG de siglas (#009778) y de las plecas de la plantilla; el theme1.xml no se usa | El tema de la plantilla es el genérico «Office», no la paleta UTCJ |
| 2026-11-25 | Botones en #007960 (verde UTCJ oscurecido); #009778 solo en logo y formas | El verde oficial con texto blanco da 3.7:1 y no pasa AA |
| 2026-11-25 | Barra superior y splash en azul marino oficial #042642 | Es el oscuro institucional; un casi-negro inventado no hace falta |
| 2026-11-25 | Ícono y splash: logo verde sobre marino, no sobre el verde primario | Sobre verde el logo desaparece y el manual no permite recolorearlo |
| 2026-11-25 | Estados: denegado #991B1B y pendiente #A16207 (antes #B91C1C / #B45309) | Con deuteranopía rojo y ámbar se confundían (ΔE 9.9); ahora ≥ 15, verificado en ColorBlindnessTest |
| 2026-11-25 | Montserrat (OFL) en títulos en lugar de Bricolage Grotesque | No hay manual UTCJ con fuente libre para apps; es la alternativa acordada |
| 2026-11-25 | StatusPill siempre lleva ícono (uno por tono) | Ningún estado debe comunicarse solo con color |
| 2026-11-25 | Fase 1 cambia valores de los tokens sin renombrarlos | Evita tocar ~40 llamadas; las pantallas se rehacen en las Fases 2–5 |
| 2026-11-26 | Login único con Firebase Auth: Microsoft (alumnos y personal UTCJ) y correo/contraseña (personal externo, cuentas creadas por el admin) | Una sola puerta de entrada; nadie se registra desde la app |
| 2026-11-26 | Perfil fijo del teléfono (alumno o guardia) en preferencias cifradas; solo «Restablecer» lo cambia | Evita que un teléfono de alumno se use como caseta o al revés |
| 2026-11-26 | Guardias: guardias/{correo} con activa:true, editado solo desde la consola | Dar de alta o de baja a un guardia no requiere tocar los teléfonos |
| 2026-11-26 | La caseta tiene ID propio (casetas/{casetaId}); la app la crea desactivada con su nombre y el admin la activa | Ya no depende de una sesión anónima; activar es un solo clic |
| 2026-11-26 | PIN local por guardia (PBKDF2, 6+ dígitos, bloqueo 5 intentos por guardia) en lugar de la contraseña única | Varios guardias se turnan y trabajan sin internet tras su primer login |
| 2026-11-26 | Cada evento de bitácora guarda guardUid (Room v4) y los documentos subidos llevan casetaId + uploadedBy | Las reglas exigen guardia activo + caseta activa en cada escritura |
| 2026-11-26 | Restablecer exige el PIN y desactiva la caseta en Firestore | Un teléfono perdido o reciclado no sigue escribiendo en la red |
| 2026-11-26 | Se retiran onboarding, elección de rol y «¿Ya te registraste?» | El login y el perfil fijo los sustituyen |
| 2026-11-26 | AccountRepository solo se activa si Firebase está inicializado en el proceso | En pruebas (Robolectric) google-services.json existe pero Firebase no arranca |
| 2026-11-26 | Panel del alumno con barra inferior Credencial · Noticias · Avisos · Perfil; «Salir» solo en Perfil | Estructura tipo «Soy UdeG»; salir por accidente en la fila no debe ser posible |
| 2026-11-26 | Credencial de dos caras en HorizontalPager; foto con iniciales hasta la Fase 4 | El guardia tomará la foto al aprobar; mientras tanto no se inventa una |
| 2026-11-26 | Código de acceso: se renueva cada 40 s y vale 60 s | El último código mostrado aún sirve 20 s mientras lo escanean |
| 2026-11-26 | Se elimina «Ya me aprobaron»; la activación llega por la nube (students/{matrícula} con la llave de este teléfono) | Un botón que el alumno toca solo no prueba nada |
| 2026-11-26 | TalkBack anuncia solo «Código renovado» (announceForAccessibility al cambiar de código) | Leer la cuenta regresiva cada segundo vuelve inusable el lector |
| 2026-11-26 | Pase vivo se conserva discreto: banda de horizonte bajo el QR del reverso | Es la idea firma, pero la credencial manda |
| 2026-11-26 | Noticias desde la API REST de WordPress de utcj.edu.mx con HttpURLConnection + org.json, detrás de NewsRepository | Sin Retrofit/Moshi: dos endpoints de solo lectura no justifican dependencias |
| 2026-11-26 | Coil 2.6 para imágenes y androidx.browser para Custom Tabs | Las únicas dependencias nuevas; las imágenes del sitio son webp grandes y Coil las cachea |
| 2026-11-26 | Caché de la portada (página 1 sin filtro) en Room v5, reemplazada en cada carga | Se ve sin internet sin crecer sin límite |
| 2026-11-26 | Chips: las 6 categorías con más notas, sin «Sin categoría» ni pop-ups | La API sí expone categorías; más de 6 chips no se leen en la fila |
| 2026-11-26 | Avisos en Room (v5): de cuenta (los genera la app con IDs estables) e institucionales (copia de avisos en Firestore) | Se ven sin internet y no se duplican |
| 2026-11-26 | Sin notificaciones push (FCM) por ahora: los avisos llegan al abrir la app | Enviar push necesita Cloud Functions (plan Blaze), que se decidió no contratar |
| 2026-11-26 | Rechazos en caseta de los últimos 14 días generan un aviso privado con el motivo | El alumno entiende por qué no pasó sin preguntarle al guardia |
| 2026-11-26 | El alumno lee sus propios eventos de access_events (regla ownsMatricula + índice matrícula/fecha) | Historial de entradas sin exponer la bitácora de otros |
| 2026-11-26 | Cada evento sube casetaNombre; casetas/ sigue siendo solo de guardias | casetas/ guarda el correo de quien la creó; el alumno no debe verlo |
| 2026-11-26 | Desfase del reloj con el encabezado Date del sitio UTCJ; aviso en Perfil si pasa de 20 s | El QR lleva la hora firmada; un reloj mal puesto se rechaza como «vencido» |
| 2026-11-26 | Tile de Ajustes rápidos + atajo dinámico «Mi código» (solo en teléfonos de alumno) | El atajo estático no sirve con el sufijo .debug; en la caseta el tile aparece no disponible |
| 2026-11-30 | Foto de credencial en Firestore `fotos/{matrícula}` (Blob) y no en Cloud Storage | Storage exige el plan Blaze; 50 KB caben de sobra en un documento (límite 1 MiB) |
| 2026-11-30 | Foto 3:4 de 360×480 px, JPEG con calidad decreciente hasta ~50 KB | Nítida a 128 dp en pantallas 3× y barata de subir por datos móviles |
| 2026-11-30 | Vista previa y captura en 4:3 y recorte con la misma fracción que dibuja la guía | Lo que el guardia ve dentro del marco es exactamente lo que se guarda |
| 2026-11-30 | En caseta, la foto vive en `files/fotos/` con la fecha de la foto como fecha del archivo | Sin tabla nueva ni migración; con la fecha se sabe si la de la nube es más nueva |
| 2026-11-30 | Las otras casetas bajan la foto al escanear (primero la local, luego la nube) | La tarjeta aparece al instante y la foto llega después; no se baja la foto de todos los alumnos |
| 2026-11-30 | Aprobar exige foto en Escanear, Aprobaciones y Alumnos; «Ahora no» cierra sin decidir | Toda aprobación queda con foto; si el alumno no trae credencial física no se le rechaza |
| 2026-11-30 | En Alumnos, «Tomar foto»/«Cambiar foto» pide confirmar que el alumno está presente | Para los aprobados antes de la fase 4 y para reemplazar una foto mala |
| 2026-11-30 | Borrar los datos de un alumno en caseta borra la foto y deja una lápida en `fotos/` | Nada se borra desde la app; la lápida propaga el borrado a las demás casetas |
| 2026-11-30 | En su teléfono, «Eliminar mis datos» borra solo la copia local de la foto (y lo dice) | El teléfono del alumno nunca escribe en Firestore; el borrado en la nube lo hace una caseta |
| 2026-11-30 | Aviso de privacidad 3.0.0: qué foto, para qué, dónde y cuánto tiempo; se pide de nuevo al abrir el panel | La foto es un dato personal nuevo; sin aceptarlo el alumno puede eliminar sus datos |
| 2026-11-30 | La prueba de flujo no toma la foto (Robolectric no tiene cámara); RegistrationPhotoTest prueba el candado con el ViewModel real | Evita meter en producción una entrada de fotos solo para pruebas |
| 2026-11-30 | El panel del guardia abre en Escanear; barra inferior Escanear · Aprobar · Visitantes · Bitácora · Más | La caseta vive en la fila: el escáner es la pantalla de inicio. El tablero pasa a «Resumen» dentro de Más |
| 2026-11-30 | Tableta (vertical y horizontal) con NavigationRail de las mismas 5 secciones; se quitó el cajón permanente | Una sola navegación que aprender en teléfono y tableta |
| 2026-11-30 | Barra superior oscura institucional: logotipo, sección, «Caseta · guardia en turno» e indicador de conexión | El guardia ve de un vistazo en qué caseta está y si lo suyo ya subió |
| 2026-11-30 | Sin red el indicador dice «Sin conexión · N pendientes»; con red y cola, «En línea · N por subir» | Saber cuántos registros esperan subir evita reiniciar el teléfono «por si acaso» |
| 2026-11-30 | El acceso permitido se registra al instante; «No permitir · 5 s» agrega un evento de reversión | La bitácora nunca pierde una entrada si la app se cierra; la reversión queda visible y no se edita nada |
| 2026-11-30 | El visor del escáner tiene altura fija (38 % en teléfono) aunque haya resultado | El guardia no pierde el encuadre ni ve saltar la pantalla con cada alumno |
| 2026-11-30 | La tarjeta de denegado ya no ofrece «entrada manual» | Evita que el atajo convierta cada rechazo en un pase; la entrada manual sigue en Más con motivo obligatorio |
| 2026-12-06 | Aprobar exige foto + casilla «Revisé su credencial»; «Rechazar» en rojo y con confirmación (Escanear y Aprobar comparten ApprovalChecklist) | El guardia no puede aprobar sin mirar la credencial física; un solo componente evita que los dos caminos se separen |
| 2026-12-06 | En Aprobar cada solicitud tiene «Revisar» (hoja con datos, foto y pasos) | Aprobar desde la lista sin ver al alumno era un atajo peligroso |
| 2026-12-06 | Kiosco: «¡Bienvenido, Ana S.!» / «No puedes pasar.», vuelve a la espera en 2 s y sigue leyendo durante el resultado | La fila no se detiene; el siguiente alumno reemplaza el resultado anterior |
| 2026-12-06 | Kiosco con plecas institucionales tenues y animación del teléfono acercándose (quieta con movimiento reducido) | Explica cómo usarlo sin texto largo; la decoración se oculta a TalkBack |
| 2026-12-06 | Bitácora: «Exportar» con texto visible y chips Todos / Permitidos / Denegados; el periodo en su propio botón | El ícono solo no se entendía; los filtros más usados quedan a un toque |
| 2026-12-06 | Variante «caseta» (edu.utcj.acceso.caseta, «Caseta UTCJ») registrada en Firebase con la firma de depuración | Demostrar alumno y caseta con un solo teléfono; datos, perfil y llaves quedan separados por app |
