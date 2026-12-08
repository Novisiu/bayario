# Bayario

**English** · [Español](#español) · [简体中文](#简体中文)

Bayario is an Android app that reminds you when to water and harvest your berries in **PokeMMO**,
so they never dry out or wither while you are offline.

- One card for each growth time: **16, 20, 42, 44 and 67 h**.
- Tap **Just planted** / **Just watered**, or long-press to set a time from a while ago.
- It works out the watering plan with the fewest waterings, and warns you before you waterlog the soil.
- Alerts when you can water, a last call before each deadline, when the berries are ripe and in their last loss-free hour.
- **Quiet hours**: choose when you would rather not water (for example, while you sleep). Bayario plans around them and, if you want, adds a watering before bed so you can sleep in.
- Fix mistakes: undo, remove the last watering or delete a planting from the **⋮** menu.
- English, Spanish (with the Spain names of the berries) and Simplified Chinese; light and dark theme, TalkBack, large fonts and landscape.
- No internet permission, no ads, no account: everything stays on your phone.

## Install

1. Download `Bayario-x.y.apk` from the [latest release](../../releases/latest) on your phone.
2. Open it and allow your browser or file manager to **install unknown apps** when Android asks.
   On Samsung, also turn off **Settings → Security and privacy → Auto Blocker** while you install.
3. Open Bayario and allow the notifications.

Requires Android 8.0 or newer.

**For alerts to arrive on time** (especially on Samsung, Xiaomi and similar phones):

- Settings → Apps → Bayario → Battery → **Unrestricted**.
- Samsung: Settings → Battery → Background usage limits → add Bayario to **Never sleeping apps**.
- In Bayario, Settings → **Test in 1 minute**, then lock the phone: the test alert should arrive.

> From 2027 Google plans to require apps installed outside the Play Store on certified Android phones
> to come from verified developers. If installing the APK stops working, you can still install it
> from a computer with `adb install`.

## Game rules it uses

| Group | Example berries | Limit until 1st watering | Limit between waterings | Minimum waterings |
|-------|-----------------|--------------------------|-------------------------|-------------------|
| 16 h  | Cheri, Pecha, Oran, Razz | 7 h | 12 h | 1 |
| 20 h  | Leppa, Figy, Wiki, Cornn | 7 h | 12 h | 2 |
| 42 h  | Pamtre, Durin, Babiri, Enigma | 8 h | 15 h | 3 |
| 44 h  | Sitrus, Lum, Kelpsy, Qualot | 8 h | 15 h | 3 |
| 67 h  | Liechi, Salac, Lansat, Starf | 8 h | 15 h | 4 |

- After planting the soil has 2/5 drops; watering fills it to 5/5.
- Missing a deadline, even by a minute, lowers the yield.
- Watering at 5/5 drops (less than 3 h after the previous watering) waterlogs the soil and costs 1 berry.
- Ripe berries can be harvested without loss for 7 h and wither after 8 h.

All of this lives in one file,
[`BerryConfig.kt`](core/src/main/kotlin/io/github/novisiu/bayario/core/BerryConfig.kt).
If the game changes, that is the only file to edit.

## How it works

### The watering plan

A planting is only two things: when it was planted and when it was watered. Everything else is
calculated from them and from the table above (G = growth time, L0 = limit until the first watering,
L = limit between waterings).

- **Minimum waterings:** n = ⌈(G − L0) / L⌉. For 67 h berries: ⌈(67 − 8) / 15⌉ = 4.
- **Window of each watering:** from *opens* to *deadline*.
  - *deadline* = previous watering + L (planting + L0 for the first one). Later than that the soil
    is dry and you lose yield.
  - *opens* = the later of two times: previous watering + 3 h, so the soil does not waterlog (not for
    the first watering, because the soil starts at 2/5), and ripening time − L × waterings still
    needed, because watering earlier would leave the soil dry before the berries ripen and cost one
    more watering.
  - Example: 67 h berries planted at 20:00 have to be watered for the first time between 03:00 and
    04:00, 7 to 8 h later, to stay at 4 waterings.
- Only the next window is exact. The following ones assume you water at the deadline, and they are
  recalculated every time you record a watering.
- **Drops:** after watering the soil shows 5/5 for 3 h and then empties evenly until the deadline.
  After planting it goes from 2/5 to 0 in L0.
- **Checks:** before saving a watering, Bayario refuses the impossible ones (before planting, in the
  future, berries already ripe) and asks first when you would waterlog the soil, water too early
  (the plan would need more waterings) or water when no more water is needed.

### Quiet hours

For every watering left, Bayario tries every time on a 5-minute grid and, with dynamic programming,
finds the plan that has:

1. with **Extra waterings so you can sleep in** on (the default): the fewest waterings inside your
   quiet hours, even if that takes more waterings in total;
2. with it off: the fewest waterings in total and, among those, the fewest inside your quiet hours.

The card shows the times that achieve that plan, and the plan and the alerts follow it. If a watering
cannot avoid your quiet hours, Bayario tells you when you plant.

### Alerts

- **When:** the watering window opens; a last call some minutes before each deadline (15 to 90,
  you choose); the berries are ripe; their last loss-free hour. With the sleep-in option off, also a
  reminder before bed when watering then would spare you a night watering.
- **Quiet hours:** alerts that would fall inside them are moved. "Ripe" waits until they end if the
  berries are still fine then; "last hour" comes before they start.
- **On time:** they are exact alarms (`AlarmManager.setExactAndAllowWhileIdle`), so they arrive even
  with the phone asleep. They are all recalculated whenever something changes, and again after a
  reboot, an app update or a change of time or time zone.
- **Never stale:** when an alarm goes off, Bayario recalculates before showing anything, so you never
  get an alert for something you already did.

### Data and code

- Plantings are saved on the phone with DataStore: the planting time and the waterings of each
  group. No server and no internet permission; every phone keeps its own plantings.
- `core/` is pure Kotlin, without Android: the plan, the soil, the checks, the alerts and the quiet
  hours, covered by more than 70 unit tests.
- `app/` follows MVVM: Compose screens, ViewModels with `StateFlow`, a repository over DataStore,
  and the alarm and notification code.

## Build it yourself

You need [Android Studio](https://developer.android.com/studio) (it includes the JDK).

```powershell
git clone https://github.com/novisiu/bayario.git
cd bayario
.\gradlew.bat :core:test        # plan logic tests (pure Kotlin)
.\gradlew.bat assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
```

On macOS or Linux use `./gradlew` instead of `.\gradlew.bat`.

To build a signed release, create your own keystore and copy
[`keystore.properties.example`](keystore.properties.example) to `keystore.properties` with your values.
That file and the keystore are in `.gitignore`: never commit them.

### Project layout

- `core/`: the watering plan, alerts and quiet hours in pure Kotlin, with unit tests.
- `app/`: Jetpack Compose (Material 3) UI, DataStore, exact alarms with `AlarmManager`, notifications.
- `app/src/main/res/values/` English texts, `values-es/` Spanish, `values-b+zh+Hans/` Simplified Chinese.

### Add a language

1. Copy `app/src/main/res/values/strings.xml` to `values-xx/strings.xml` (xx = language code) and translate it.
   Set `language_tag` to that code. Leave out `app_name`.
2. Add the language, with its country, to `app/src/main/res/xml/locales_config.xml`.
3. Add the berry names: a new field in `Berry` and in each berry of `BerryConfig.kt`.
4. Teach `Berry.name()` and `TimeFormatter.forLanguage()` the new code.

## Disclaimer

Bayario is an unofficial, fan-made tool. It is not affiliated with, endorsed or sponsored by
PokeMMO, Nintendo, Game Freak, Creatures Inc. or The Pokémon Company. Pokémon and the berry names
are trademarks of their respective owners. All icons in the app are original.

## License

[MIT](LICENSE)

---

## Español

Bayario es una app Android que te avisa de cuándo regar y recoger tus bayas en **PokeMMO**,
para que no se sequen ni se marchiten mientras no juegas.

- Una tarjeta por cada tiempo de crecimiento: **16, 20, 42, 44 y 67 h**.
- Pulsa **Acabo de plantar** / **Acabo de regar**, o mantén pulsado para indicar una hora de hace un rato.
- Calcula el plan con los riegos mínimos y te avisa antes de encharcar la tierra.
- Avisos cuando ya puedes regar, un último aviso antes de cada límite, cuando están maduras y en su última hora sin pérdida.
- **Horario de descanso**: elige cuándo prefieres no regar (por ejemplo, mientras duermes). Bayario planifica alrededor y, si quieres, añade un riego antes de dormir para que no tengas que madrugar.
- Corrige errores: deshacer, quitar el último riego o borrar una plantación desde el menú **⋮**.
- Español (con los nombres de las bayas de España), inglés y chino simplificado; tema claro y oscuro, TalkBack, letra grande y horizontal.
- Sin permiso de internet, sin anuncios y sin cuentas: todo se queda en tu móvil.

### Instalar

1. Descarga `Bayario-x.y.apk` de la [última versión](../../releases/latest) desde el móvil.
2. Ábrelo y permite que el navegador o el gestor de archivos **instale aplicaciones desconocidas** cuando Android lo pida.
   En Samsung, desactiva también **Ajustes → Seguridad y privacidad → Bloqueador automático** mientras instalas.
3. Abre Bayario y permite las notificaciones.

Necesita Android 8.0 o superior.

**Para que los avisos lleguen a su hora** (sobre todo en Samsung, Xiaomi y similares):

- Ajustes → Aplicaciones → Bayario → Batería → **Sin restricciones**.
- Samsung: Ajustes → Batería → Límites de uso en segundo plano → añade Bayario a **Aplicaciones que nunca se suspenden**.
- En Bayario, Ajustes → **Probar en 1 minuto** y bloquea el móvil: debería llegar el aviso de prueba.

> Google prevé exigir desde 2027 que las apps instaladas fuera de Play Store en móviles Android certificados
> sean de desarrolladores verificados. Si deja de poder instalarse el APK, se puede seguir instalando
> desde un ordenador con `adb install`.

### Cómo funciona

**El plan de riego.** Una plantación son solo dos datos: cuándo se plantó y cuándo se regó. Todo lo
demás se calcula a partir de ellos y de la tabla del juego (G = crecimiento, L0 = límite hasta el
primer riego, L = límite entre riegos).

- **Riegos mínimos:** n = ⌈(G − L0) / L⌉. Para las de 67 h: ⌈(67 − 8) / 15⌉ = 4.
- **Ventana de cada riego:**
  - *Límite* = riego anterior + L (plantación + L0 en el primero). Más tarde, la tierra está seca y
    pierdes rendimiento.
  - *Apertura* = la más tardía de dos horas: riego anterior + 3 h, para no encharcar (no en el primero,
    porque la tierra empieza en 2/5), y maduración − L × riegos que faltan, porque regar antes dejaría
    la tierra seca antes de madurar y costaría un riego más.
  - Ejemplo: las de 67 h plantadas a las 20:00 se riegan por primera vez entre las 03:00 y las 04:00
    (de 7 a 8 h después) para quedarse en 4 riegos.
- Solo la próxima ventana es exacta: las siguientes suponen que riegas en el límite y se recalculan
  cada vez que registras un riego.
- **Gotas:** tras regar, la tierra marca 5/5 durante 3 h y luego se vacía de forma uniforme hasta el
  límite. Al plantar, baja de 2/5 a 0 en L0.
- **Comprobaciones:** antes de guardar un riego, Bayario rechaza los imposibles (antes de plantar, en
  el futuro, ya maduras) y pregunta si encharcarías, si riegas antes de tiempo (el plan necesitaría
  más riegos) o si ya no hace falta regar.

**Horario de descanso.** Para cada riego pendiente, Bayario prueba todas las horas en pasos de
5 minutos y, con programación dinámica, busca el mejor plan. Con **Regar más veces para no madrugar** (activado
por defecto) prioriza tener menos riegos en tu horario, aunque haga falta alguno más; desactivado,
hace los riegos mínimos y, entre esos planes, el que menos riegos deja en tu horario. La tarjeta, el plan y los avisos siguen ese plan, y si un riego
no puede evitar tu horario, te lo dice al plantar.

**Avisos.** Cuando se abre la ventana de riego, un último aviso unos minutos antes de cada límite
(de 15 a 90, a tu elección), cuando maduran y en su última hora sin pérdida. Los que caerían en tu
horario de descanso se mueven fuera de él. Son alarmas exactas (`AlarmManager`), llegan aunque el
móvil esté en reposo, se recalculan con cada cambio y también tras reiniciar, actualizar la app o
cambiar la hora. Al sonar, Bayario recalcula antes de avisar, así que nunca te avisa de algo que ya
hiciste.

**Datos y código.** Las plantaciones se guardan en el móvil con DataStore, sin servidor ni permiso de
internet. `core/` es Kotlin puro con más de 70 tests; `app/` sigue MVVM con Jetpack Compose.

### Compilar e idiomas

Los pasos para compilar, la estructura del proyecto y cómo añadir un idioma están en la parte en inglés.
Los textos en español están en `app/src/main/res/values-es/strings.xml`, y los datos del juego en
[`BerryConfig.kt`](core/src/main/kotlin/io/github/novisiu/bayario/core/BerryConfig.kt).

### Aviso

Bayario es una herramienta no oficial hecha por fans. No está afiliada, respaldada ni patrocinada por
PokeMMO, Nintendo, Game Freak, Creatures Inc. ni The Pokémon Company. Pokémon y los nombres de las bayas
son marcas de sus respectivos propietarios. Todos los iconos de la app son originales.

### Licencia

[MIT](LICENSE)

---

## 简体中文

Bayario 是一款 Android 应用，提醒你在 **PokeMMO** 中什么时候给树果浇水、什么时候收获，
让树果在你不在线时也不会干枯或枯萎。

- 每种生长时间一张卡片：**16、20、42、44 和 67 小时**。
- 点击“刚种下”/“刚浇完水”，或长按按钮选择之前的时间。
- 自动计算浇水次数最少的计划，并在土壤积水前提醒你。
- 可以浇水时、每次截止前、树果成熟时以及无损收获的最后一小时都会提醒你。
- **休息时段**：选择你不想浇水的时间（例如睡觉时），Bayario 会避开这段时间安排浇水。
- 支持撤销、删除上一次浇水或删除种植（卡片右上角的 **⋮** 菜单）。
- 支持英语、西班牙语和简体中文；浅色和深色主题。
- 没有网络权限、没有广告、不需要账号：所有数据都只保存在你的手机上。

**工作原理**：

- 每次种植只记录种植时间和浇水时间，其余全部根据游戏规则计算（G = 生长时间，L0 = 第一次浇水的期限，L = 两次浇水的间隔期限）。
- 最少浇水次数 n = ⌈(G − L0) / L⌉，例如 67 小时树果为 4 次。每次浇水都有一个时间窗口：最晚为上次浇水 + L，最早为上次浇水 + 3 小时（避免积水），且不能早到需要多浇一次。
- 休息时段：以 5 分钟为单位尝试所有时间，用动态规划找出最合适的计划：默认尽量不在休息时段浇水（必要时多浇一次）；关闭“多浇几次，不用早起”后则按最少次数浇水。
- 提醒使用精确闹钟，重启手机或修改时间后会自动重新设置；响起时会重新计算，不会提醒已经做过的事。

**安装**：在手机上从[最新版本](../../releases/latest)下载 `Bayario-x.y.apk`，打开后按提示允许“安装未知应用”。
需要 Android 8.0 或更高版本。为了准时收到提醒，请在系统设置中把 Bayario 的电池使用设为“不受限制”。

**声明**：Bayario 是粉丝制作的非官方工具，与 PokeMMO、Nintendo、Game Freak、Creatures Inc. 及
The Pokémon Company 均无关联。Pokémon 及树果名称是其各自所有者的商标。应用中的所有图标均为原创。
许可证：[MIT](LICENSE)。
