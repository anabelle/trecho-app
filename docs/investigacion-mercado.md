# Investigación de mercado — Pasos (nombre provisional)

Fecha: 8-dic-2026  
Estado: Pre-inicio (insumo para spec de producto, UX/UI y naming)

---

## 1. Resumen ejecutivo

La categoría **"walk to unlock"** (caminar para desbloquear apps distractoras) ha ganado tracción real como alternativa física a los bloqueadores de pantalla tradicionales. Sin embargo, en **Android** el mercado está partido en dos mundos desconectados:

1. **Apps comerciales en Play Store** (*StepBlock*, *Fit App Blocker*, *Focus On Walk*, *Touch Grass*): implementan el concepto, pero son de código cerrado, dependen de suscripciones o muros de pago agresivos y piden permisos muy sensibles (`AccessibilityService`, datos de salud) generando desconfianza.
2. **Ecosistema FOSS / F-Droid** (*Mindful*, *DigiPaws*, *TimeLimit*, *TapBlok*, *Nudge*): muy buena reputación en privacidad y control de tiempo, pero **no existe hoy un referente open source en F-Droid de "camina para desbloquear"** con podómetro.

**Oportunidad clara para Pasos:** ocupar la intersección **Android + caminar para desbloquear + 100 % local y sin permiso de red + software libre (F-Droid primero) + diseño humano sin castigo**.

---

## 2. Los dos modelos de mecánica en el mercado

Antes de comparar competidores conviene separar las dos filosofías dominantes:

| Modelo | Cómo funciona | Referentes | Ventajas | Desventajas |
|---|---|---|---|---|
| **A. Banco de minutos ("tarjeta de débito")** | Cada X pasos ganas Y minutos de pantalla (ej. 50 pasos = 1 min). | *Steppin* (iOS), *StepBlock*, *Fit App Blocker* (Break Mode) | Promueve movimiento repartido durante todo el día. | Micro-gestión mental constante; ansiedad por quedarse sin saldo; corta sesiones a mitad. |
| **B. Puerta diaria (meta del día)** | Las apps elegidas quedan bloqueadas hasta cumplir la meta diaria; al lograrla, se liberan el resto del día. | *StepLock* (iOS), **Pasos** | Regla trivial de entender; empuja a caminar temprano y luego te deja tranquilo. | No frena el scroll nocturno una vez alcanzada la meta. |

**Encaje con v0:** el modelo **B (puerta diaria con 2.000 pasos por defecto)** es más simple, menos ansioso y coherente con la filosofía *«honesto, sin castigo»*. Además reduce drásticamente la complejidad técnica y de UX de la v0.

---

## 3. Mapa competitivo

### 3.1 Competidores directos en Android (Google Play)

| App | Mecánica | Fuente de pasos | Modelo de negocio | Puntos fuertes | Debilidades / fricciones |
|---|---|---|---|---|---|
| **StepBlock / StepBloc** | Pasos para ganar minutos o cumplir meta; incluye *Strict Mode*. | Podómetro interno | Freemium con IAP (~\$4,99/mes, ~\$24,99 pase, ~\$39,99 lifetime). | UX clara, foco directo en doomscrolling. | Código cerrado; suscripción cara para una utilidad simple; susceptible a agitar el móvil. |
| **Fit App Blocker** | Bloqueo por meta diaria, *Break Mode* (1.000 pasos = pausa), horarios nocturnos y *Sabbath*. | **Health Connect** (wearables y apps de salud) | Freemium con IAP para funciones avanzadas. | Soporta relojes vía Health Connect; bloquea hasta Android TV; opción de *accountability partner*. | Código cerrado; muchas funciones detrás de pago; alcance más complejo/pesado. |
| **HonorFit** | Intercambia pasos u otros ejercicios (flexiones) por tiempo de app. | Health Connect / sensores | Freemium | Variedad de ejercicios, no solo caminar. | Más cerca de app de fitness/gamificación que de utilidad sobria. |
| **Focus On Walk** / **Walk to Unlock Screen Time** | Bloqueo por combinación de tiempo/pasos. | Sensor interno / sincronización | Freemium / anuncios | Planteamiento sencillo. | Menor pulido, código cerrado, dudas de privacidad por permisos de accesibilidad. |
| **Touch Grass** | Bloquea apps hasta salir al exterior (verificación física / foto / movimiento). | Cámara / GPS / sensores | Freemium con quejas de paywall | Gancho viral y memorable. | Quejas de paywalls y recelo por permisos de cámara/accesibilidad/ubicación. |
| **Lapse** *(proyecto indie Reddit)* | Bloquea tras límite de pantalla y exige caminar para desbloquear; mapa "niebla de guerra". | Sensor / GPS | Proyecto indie | Propuesta creativa y cercana a la comunidad Android. | Nicho temprano, menor madurez y dependencia de mapa/gamificación. |

### 3.2 Referentes en iOS (inspiración de categoría y UX)

- **Steppin** *(Paul English, co-fundador de Kayak)*: el gran catalizador mediático del concepto (*Lifehacker*, *Fast Company*). Usa modelo de banco de minutos con Apple Health y es gratuita. Demuestra que el mensaje *"gana tu tiempo de pantalla caminando"* conecta fuerte con el público general sin necesidad de estética de gimnasio.
- **StepLock** *(25Bugs GmbH)*: el referente más parecido a **Pasos** en mecánica (puerta diaria hasta alcanzar meta de pasos, con soporte para Apple Watch y otros entrenamientos vía Apple Health). Freemium con IAP. Muestra que el modelo de puerta diaria funciona y que los usuarios valoran incluir relojes y flexibilidad cuando algo sale mal.

### 3.3 Ecosistema FOSS / F-Droid (donde arranca Pasos)

| App | Licencia | Qué hace | Relación con Pasos |
|---|---|---|---|
| **Mindful** | GPL-2.0 | Suite completa de bienestar digital offline (límites por app, bloqueo de Reels/Shorts, horarios, *Invincible Mode*). | Estándar de calidad UX y confianza en FOSS; **no usa pasos**. |
| **DigiPaws** | GPL-3.0 | Bloqueador gamificado (puntos *Aura*, modo anti-desinstalación *TechRehab*, bloqueo de Shorts). | Muestra demanda de bloqueadores FOSS con gancho conductual; muy gamificado, **no usa pasos**. |
| **TimeLimit** | GPL-3.0 | Control horario y presupuestos de tiempo muy granulares; soporte multi-usuario. | Clásico fiable de F-Droid, orientado a reglas estrictas/parentales; **no usa pasos**. |
| **TapBlok** | Open source (GitHub) | Bloquea apps hasta escanear un **código QR o etiqueta NFC** puesta lejos. | Pariente filosófico más cercano en FOSS: fricción física real para romper el piloto automático. |
| **Nudge** | Open source (GitHub / F-Droid) | Fricción suave (pausa antes de abrir, contador de apertura, pensado para TDAH). | Referente del tono amable y no punitivo. |
| **Paseo** / **Privacy Friendly Pedometer** | Open source (F-Droid) | Podómetros 100 % locales sin red ni rastreadores. | Referentes de sensor local en F-Droid. **Ojo:** el nombre *Paseo* ya existe en F-Droid (muy cercano a *Pasos*). |

---

## 4. Dolores reales de los usuarios (qué falla hoy)

Al revisar reseñas y discusiones en comunidades Android (`r/Android`, `r/digitalminimalism`, `r/productivity`), se repiten cinco frustraciones:

1. **Fatiga de suscripciones y paywalls engañosos:** bloquear más de 2 apps o ajustar metas suele quedar detrás de pagos recurrentes de \$5/mes o pruebas gratuitas que cobran al olvidar cancelar.
2. **Desconfianza por permisos invasivos:** los bloqueadores en Android requieren `AccessibilityService` (capaz de leer qué ocurre en pantalla) y datos de actividad física. En apps propietarias conectadas a internet, los usuarios desconfían de telemetría oculta.
3. **Bloqueos punitivos o sin salida de emergencia:** cuando el usuario necesita abrir una app bloqueada por un motivo real (un código 2FA, un mensaje importante en una app social, un imprevisto), los bloqueadores demasiado rígidos generan frustración y terminan desinstalados.
4. **Guerra contra uno mismo ("bypass"):** en Reddit se advierte que cualquier bloqueador por software puede sortearse (forzar detención, modo seguro, agitar el teléfono). Las apps que intentan ser "imposibles de vencer" acaban volviéndose complejas, frágiles y desagradables; las que apuestan por **romper el piloto automático con honestidad** retienen mejor a usuarios adultos.
5. **Pasos hechos sin el teléfono encima:** quienes caminan por casa o entrenan con reloj deportivo (Garmin, Wear OS, etc.) se frustran cuando sus pasos no cuentan porque el teléfono quedó en la mesa.

---

## 5. Hallazgos técnicos que afectan la estrategia de mercado

### 5.1 Garmin en v1: Health Connect resuelve el problema sin romper la privacidad
- Desde **mediados de 2025** (Garmin Connect v5.14.1+), Garmin soporta escritura nativa (unidireccional) de **pasos y entrenamientos hacia Android Health Connect** en Android 14+ (y Android 13 con la app de Health Connect).
- **Impacto estratégico:** en v1 **no hace falta integrar ninguna API cloud de Garmin ni añadir red/cuentas a Pasos**. Leyendo pasos localmente desde Health Connect se cubre Garmin, Samsung Health, Fitbit y Wear OS a la vez manteniendo la promesa *"todo local, sin cuentas, sin red"*.
- **Matices a prever en UX (v1):** los pasos llegan cuando el reloj sincroniza con Garmin Connect (no en tiempo real continuo) y el usuario puede necesitar subir la prioridad de Garmin Connect en los ajustes de Health Connect para evitar conflictos con el podómetro del teléfono.

### 5.2 Google Play vs. F-Droid en `AccessibilityService`
- Google Play aplica revisiones estrictas y rechazos frecuentes a bloqueadores que usan `AccessibilityService`: exige no declarar `isAccessibilityTool="true"` (reservado a accesibilidad por discapacidad), mostrar un aviso destacado (*Prominent Disclosure*) antes del permiso del sistema, incluir un párrafo explícito en la descripción de Play Store y enviar video en el formulario de declaración.
- **Impacto estratégico:** la decisión de v0 (**F-Droid + APK primero, Play Store después**) está totalmente validada. Aun así, conviene aislar el detector de app en primer plano detrás de una interfaz limpia para poder evaluar `AccessibilityService` frente a `UsageStatsManager` + overlay si más adelante se publica en Play Store.

### 5.3 Alerta temprana de naming
- En **F-Droid** ya existe el podómetro libre **Paseo** (muy parecido a *Pasos*).
- En **Google Play**, *"Pasos"* es una palabra genérica saturada de podómetros comerciales, lo que dificulta encontrar la app por nombre.
- Conviene tratar el nombre definitivo como una decisión importante antes de publicar en tiendas.

---

## 6. Posicionamiento recomendado para Pasos

### 6.1 Público objetivo inicial (*early adopters*)
1. **Comunidad F-Droid / privacidad / minimalismo digital:** usuarios técnicos o conscientes de su privacidad que rechazan suscripciones, cuentas y telemetría, y buscan una herramienta limpia que haga una sola cosa bien.
2. **Personas que buscan un empujón matutino amable:** gente que quiere caminar 15–20 minutos al día (2.000 pasos) antes de abrir redes sociales, sin gamificación infantil ni bloqueos carcelarios.

### 6.2 Propuesta de valor y diferenciadores
> *«Tu trato diario contigo mismo: camina tu meta antes de abrir las apps que te distraen. Gratis, libre, sin cuentas y sin acceso a internet.»*

Cinco diferenciadores claros frente a la competencia actual:
1. **Confianza verificable:** código abierto + **sin permiso `INTERNET`** en Android. El mayor miedo de los bloqueadores (privacidad de `AccessibilityService` y datos de salud) desaparece por diseño.
2. **Gratis de verdad:** sin límite artificial de 2 apps, sin suscripción, sin anuncios.
3. **Humano y sin castigo:** botón de emergencia honesto que desbloquea un rato y simplemente deja registro, sin romper rachas ni humillar al usuario.
4. **Seguro por defecto:** llamadas, mensajes y mapas nunca se bloquean (protección explícita contra quedarse incomunicado).
5. **Simple:** meta diaria única en lugar de contabilidad constante de minutos.

### 6.3 Qué NO hacer (anti-patrones de la competencia a evitar en v0)
- No añadir cuentas, sincronización en la nube ni correos de "accountability".
- No introducir gamificación pesada (monedas, avatares, penalizaciones de racha).
- No intentar competir en amplitud con *Mindful* (bloqueo de Shorts/Reels, modos de sueño, perfiles múltiples, anti-desinstalación extrema).
- No depender de GPS (gasta batería y asusta por privacidad).

---

## 7. Próximos pasos sugeridos (pre-inicio)

Con esta base de mercado, las siguientes etapas quedan bien encaminadas:

1. **Refinar la spec de producto (v0 y frontera con v1):**
   - Mecánica exacta del botón de emergencia (duración por defecto, pequeña fricción opcional para evitar pulsarlo en piloto automático, cómo se muestra el registro).
   - Reglas de apps protegidas (qué se detecta automáticamente como llamadas/mensajes/mapas).
   - Casos borde del sensor `TYPE_STEP_COUNTER` (reinicio del móvil a mitad del día, cambio de medianoche/zona horaria, inyección simulada para pruebas en emulador).
   - Arquitectura del bloqueo (`AccessibilityService` vs. `UsageStatsManager`) pensando en F-Droid hoy y Play Store mañana.
2. **Diseño UX/UI y flujos clave:**
   - Onboarding de permisos (el punto #1 de abandono en bloqueadores Android) destacando *"sin permiso de internet"*.
   - Pantalla principal (progreso del día + historial honesto), selector de apps, pantalla de bloqueo y notificación persistente de progreso.
3. **Naming definitivo:**
   - Buscar un nombre corto y memorable que evite colisión con *Paseo* (F-Droid) y la genericidad de *"Pasos"* en Play Store, funcionando bien en español e idealmente entendible fuera.
