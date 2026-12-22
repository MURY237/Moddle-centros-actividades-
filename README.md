# Actividades Moodle

Desarrollada por **Mury237**.

Aplicación Android para seguir un Moodle de centro educativo (Moodle Centros, Moodle propio
del instituto, etc.) sin entrar en él: qué hay que entregar y cuándo, los apuntes y los
anuncios de cada asignatura, las notas y todo lo que cambia. Se puede consultar sin conexión.

## Cómo accede a los datos

Moodle **no permite consultar las actividades de alguien solo con su nombre de usuario**.
La app usa los Web Services oficiales de Moodle, que exigen un token asociado a la cuenta:

| Modo de acceso | Cuándo usarlo |
|---|---|
| iDEA/Séneca por navegador | Centros con SSO (Moodle Centros de Andalucía) |
| Correo (o usuario) + contraseña | Centros con login propio de Moodle |
| Token manual | Centros donde el perfil muestra «Claves de seguridad» |

En el modo SSO la app abre `admin/tool/mobile/launch.php` en el navegador del
sistema; el usuario se autentica en iDEA y Moodle devuelve el token a la app
mediante el esquema `moodleactividades://`. La app valida que la firma
(`md5(wwwroot + passport)`) corresponda al sitio solicitado antes de aceptar el
token, de modo que otra aplicación no pueda inyectar uno ajeno. La contraseña
nunca pasa por la app.

El campo de acceso admite tanto el **correo electrónico** como el nombre de usuario:
ambos viajan en el parámetro `username` y es Moodle quien los resuelve. Entrar con
el correo solo funciona si el centro tiene activada la opción
«Permitir identificarse mediante el email» (`authloginviaemail`); si falla, usa el
nombre de usuario.

El token se obtiene contra `/login/token.php` con el servicio `moodle_mobile_app`.
La contraseña **no se almacena**: solo se guarda el token, cifrado con una clave del
almacén de claves de Android (`EncryptedSharedPreferences`) y con la copia de
seguridad del sistema desactivada (`allowBackup="false"`). La URL del centro siempre
se usa en HTTPS, aunque se escriba con `http://`.

Para generar un token manualmente en Moodle:
*Perfil → Preferencias → Claves de seguridad → «Moodle mobile web service»*.

## Qué hace

Cinco pestañas (desde la 3.0). «Atrás» deshace el camino y termina en Inicio.

| Pestaña | Qué hay |
|---|---|
| **Inicio** | Lo siguiente que hay que entregar y cuánto queda, los próximos 7 días, lo que ha cambiado, las últimas notas y el próximo autobús |
| **Tareas** | Lista por plazo o calendario mensual, con filtro por asignatura y estado. La ficha enseña el enunciado, los adjuntos, lo que entregaste y lo que devolvió el profesor |
| **Asignaturas** | Los temas de cada una con sus apuntes, enlaces y actividades, el tablón de anuncios y un buscador |
| **Notas** | Últimas notas, evolución y media de cada asignatura y qué hace falta para aprobar |
| **Más** | Avisos y movimientos, faltas, horario y autobús, grupos, NetAcad y ajustes |

Además:

- Guarda la última carga correcta: al abrir la app se ve todo al instante y, si el centro no
  responde, un aviso dice de cuándo son los datos en lugar de una pantalla vacía.
- Avisa de entregas próximas, notas, anuncios del profesorado, apuntes y actividades nuevas,
  con la antelación, la frecuencia y la hora que se elijan. Cada aviso abre su ficha.
- Apunta en «Movimientos» todo lo que cambia en Moodle de una consulta a otra.
- Tiene un **widget** con las próximas entregas y exámenes, y **accesos directos** al mantener
  pulsado el icono: tareas, apuntes, notas y horario.
- Añade cualquier entrega al calendario del móvil.
- Tema claro, oscuro o el del móvil y, desde Android 12, los colores del fondo de pantalla.

### Tareas y calendario

- **Pendiente** es lo que todavía se puede hacer: lo que está en plazo y lo que ha vencido
  pero el profesor admite con retraso (la fecha de corte de la tarea), que sale el primero.
- El plazo es el de cada alumno: si el profesor ha dado una **prórroga**, cuenta esa.
- El calendario enseña cada día las entregas de Moodle y, como cuadrados, los exámenes
  apuntados en los grupos. Cada asignatura tiene su color, el mismo en toda la app.
- La ficha pide a Moodle, al abrirla, qué se entregó (ficheros o texto), si se quedó en
  borrador, el comentario de la corrección y los ficheros que ha devuelto el profesor.

### Asignaturas

La misma estructura de temas que en la web, con sus subsecciones (Moodle 4.5 o posterior). Un
documento se baja y se abre al tocarlo; una tarea o un cuestionario abre su ficha. Lo que ha
aparecido o cambiado desde la última visita lleva la etiqueta «Nuevo». El buscador encuentra
asignaturas, temas, recursos y ficheros, sin tildes ni mayúsculas y también sin conexión.

Los anuncios son los del foro de avisos de cada asignatura, el que solo escribe el profesorado.

### Notas

- La evolución y la media de cada asignatura, con todas las notas llevadas a 10. Una nota
  oculta sale en la gráfica, pero no cuenta en la media: aún puede cambiar.
- **«Para terminar con un…»** dice qué media hace falta en lo que queda por calificar. Es
  orientativo: supone que todo vale lo mismo, porque Moodle no dice cuánto pesará cada cosa.

## Funciones de la API usadas

| Función | Uso |
|---|---|
| `tool_mobile_call_external_functions` | Agrupar hasta diez llamadas en una petición, como la app oficial |
| `core_webservice_get_site_info` | Validar el token y leer el nombre del usuario |
| `core_enrol_get_users_courses` | Las asignaturas, tengan o no actividades |
| `core_course_get_contents` | Los temas de cada asignatura con sus materiales |
| `mod_forum_get_forums_by_courses`, `mod_forum_get_forum_discussions` | Los anuncios del profesorado |
| `mod_assign_get_assignments` | Listar las tareas, su enunciado y sus adjuntos |
| `mod_assign_get_grades` | Las notas de muchas tareas a la vez, si el centro no abre el libro |
| `mod_assign_get_submission_status` | Si cada tarea está entregada y calificada, su prórroga, lo entregado y lo devuelto |
| `gradereport_user_get_grade_items` | Leer la calificación de cada tarea y el comentario del profesor |
| `mod_quiz_get_quizzes_by_courses` | Listar los cuestionarios (exámenes tipo test), hechos o no |
| `mod_quiz_get_user_attempts` | Saber si un cuestionario está hecho |
| `mod_quiz_get_user_best_grade` | Leer la nota de un cuestionario |
| `core_calendar_get_action_events_by_timesort` | Añadir otras actividades con fecha |

Con cien tareas, una carga completa eran más de cien peticiones y ahora son unas veinte. Si el
centro no abre la llamada agrupada, se hacen de una en una, como antes. Moodle corta cada lote en la primera
llamada que falla: las que faltan se piden otra vez en un lote nuevo.

## Cuestionarios (exámenes tipo test)

Hasta la 2.6 los cuestionarios salían del calendario, que solo lista lo que aún queda por
hacer: al terminar un examen desaparecía de la app, y con él su nota. Desde la 2.7 se leen
con la API de cuestionarios:

1. `mod_quiz_get_quizzes_by_courses` da todos los de tus asignaturas, con su cierre y
   sobre cuánto son.
2. `mod_quiz_get_user_attempts` dice si tienes un intento terminado: entonces cuenta como
   **entregado**, aunque haya cerrado.
3. `mod_quiz_get_user_best_grade` da la nota que cuenta, si las opciones de revisión del
   cuestionario permiten verla.

La nota sale en la ficha del cuestionario y en **Notas**, también cuando el libro de
calificaciones no la enseña. Los cerrados hace más de tres semanas no se vuelven a
consultar: se usa lo que se leyó la última vez. Si el centro no deja usar esta API, la app
vuelve a sacarlos del calendario.

Notas se monta a la vez que Tareas, así que su primera carga ve los exámenes de la carga
anterior; en cuanto Tareas guarda la suya, Notas los añade sin volver a preguntar a Moodle
(desde la 2.7.1).

Si aun así falta alguno, al final de **Notas** está **¿Falta algún examen tipo test?
Comprobar**: dice si el centro permite las tres funciones, cuántos cuestionarios devuelve
Moodle y, para los 25 más cercanos a hoy, sus intentos y su nota o el error exacto. Se puede
copiar; no lleva el token ni nada de la sesión.

## Enunciados y adjuntos

`mod_assign_get_assignments` devuelve, junto a cada tarea, su enunciado en HTML y la
lista de archivos que el profesorado adjuntó. La app pinta el enunciado tal cual y
descarga los adjuntos a su caché para abrirlos con el visor del móvil.

Los archivos se sirven por `webservice/pluginfile.php`, que exige el token en la
propia URL. Ese token se añade **solo en el momento de la descarga**: en la copia
guardada de las actividades queda la URL limpia, sin credencial alguna.

## Avisos

Hay siete canales de notificación independientes, para poder silenciar uno sin perder
los otros. Todos llegan con la app cerrada:

| Canal | Cuándo avisa | Cada cuánto se mira |
|---|---|---|
| Notas | Nota nueva, corregida o publicada (estaba oculta) y comentarios del profesor | Cada hora (30 min, 2 h o con las demás) |
| Anuncios del profesorado | Se publica algo en el foro de avisos de una asignatura | Con las notas |
| Entregas próximas | La tarea sigue sin entregar y su plazo entra en la antelación elegida | De 1 vez al día a cada hora |
| Apuntes y materiales | Aparece un material, se abre uno que tenía candado o se vuelve a subir un fichero | Igual |
| Actividades nuevas | Aparece una tarea, cuestionario o foro que no estaba | Igual |
| Otros movimientos de Moodle | Cambia un plazo, una entrega vuelve a estar pendiente o se retira una actividad | Igual |
| Grupos: chat y exámenes | Alguien escribe en el chat o apunta un examen en uno de tus grupos | Cada 15 minutos |

Las notas y los anuncios se miran aparte con una consulta ligera (el libro de calificaciones y
los foros de avisos: media docena de peticiones), por eso pueden ir cada hora sin gastar
batería. Si Moodle anula el acceso, la app lo dice una vez con una notificación: antes los
avisos dejaban de llegar sin más. Cada aviso de
nota dice la nota sobre cuánto es («Nota nueva: 8,50 / 10»), si aprueba, el comentario del
profesor y cómo queda el total del curso, suena y asoma por arriba, y al tocarlo abre la
ficha de esa nota. Si llegan varias a la vez van juntas y suenan una sola vez.

### Movimientos

Cada vez que la app consulta Moodle, al refrescar en pantalla o en segundo plano, compara
con la consulta anterior y apunta lo que ha cambiado en «Movimientos» (la campana de Inicio o
«Más › Avisos y movimientos»), con filtros por notas, anuncios, material, actividades, plazos y
entregas. Tocar un movimiento abre su ficha.

| Movimiento | Avisa |
|---|---|
| Nota nueva, cambiada o publicada; comentario nuevo del profesor | Sí (canal Notas) |
| Anuncio nuevo del profesorado | Sí (canal Anuncios del profesorado) |
| Material nuevo o actualizado (varios de una asignatura, en un solo aviso) | Sí (canal Apuntes y materiales) |
| Actividad nueva (varias de una asignatura, en un solo aviso) | Sí (canal Actividades nuevas) |
| Plazo ampliado o adelantado, entrega que vuelve a estar pendiente, actividad retirada, nota retirada | Sí (canal Otros movimientos) |
| Entrega registrada o intento terminado, nota ocultada, total del curso que cambia solo | No, solo se apunta |

Cada calificación se reconoce por el enlace de su actividad, no solo por el nombre: una
asignatura puede tener dos que se llaman igual (la tarea para subir el examen y la nota del
examen), y la 2.11 las cruzaba y apuntaba una «Nota retirada» en cada comprobación. La
2.11.1 lo corrige y borra esas repeticiones del registro. Desde la 3.0 cada una tiene también
su propia ficha y sus propias correcciones a mano.

Un material se da por actualizado cuando cambia alguno de sus ficheros, y no cuando cambia su
enlace: Moodle lo renueva aunque el profesor solo toque la descripción.

La comparación se hace antes de guardar la carga nueva: hasta la 2.10, si el alumno abría
la app y refrescaba antes que la comprobación de fondo, la novedad se perdía y no avisaba.
Para no avisar en falso, en la primera carga no hay movimientos, una asignatura cuyo libro
de calificaciones no ha respondido no se compara (se conserva su última versión leída) y
los cuestionarios solo se comparan si las dos cargas los leyeron por la misma vía.

Si el servidor de grupos tiene montados los avisos de Firebase (abajo), los mensajes y
exámenes llegan **al momento**. Si no, se miran cada 15 minutos, que es lo más frecuente que
Android permite sin un servidor de notificaciones. Lo que ya se ha leído con el chat abierto
no se vuelve a avisar, los mensajes propios tampoco, y con el chat de ese grupo en pantalla
sus avisos se callan.

### Avisos al instante con Firebase (una vez)

Cuando alguien envía un mensaje o apunta un examen, la app pide a la función `avisar` de
Supabase que avise a los demás. La función comprueba que el mensaje es de quien llama, que
es reciente y que no se ha avisado ya, y lo manda por Firebase Cloud Messaging solo a los
móviles de los miembros del grupo.

1. En [console.firebase.google.com](https://console.firebase.google.com) crea un proyecto
   (Analytics no hace falta).
2. Añade una app **Android** con el paquete `com.asir.moodleactividades` y descarga
   `google-services.json`. Lo que lleva es público por diseño, como la clave pública de
   Supabase.
3. En GitHub: *Settings → Secrets and variables → Actions → New repository secret*, con
   nombre `FIREBASE_JSON` y como valor el contenido entero de ese fichero.
4. En Firebase: *Configuración del proyecto → Cuentas de servicio → Generar nueva clave
   privada*. Ese JSON **sí es secreto**: no va en la app ni en el repositorio.
5. En Supabase: *Edge Functions → Secrets*, añade `FIREBASE_CUENTA` con el contenido de ese
   JSON.
6. En Supabase: *SQL Editor*, ejecuta otra vez `supabase/esquema.sql` (añade las tablas
   `dispositivos` y `avisados`).
7. En Supabase: *Edge Functions → Deploy a new function → Via Editor*, nombre `avisar`,
   pega `supabase/functions/avisar/index.ts` y despliega. Con la CLI es
   `supabase functions deploy avisar`.
8. La siguiente versión que compile GitHub ya lleva Firebase. Al abrirla, cada móvil se
   apunta solo.
9. Opcional, pero recomendable: en [console.cloud.google.com](https://console.cloud.google.com),
   *APIs y servicios → Credenciales*, abre la clave de Android que creó Firebase y, en
   *Restricciones de API*, deja solo **Firebase Cloud Messaging API** y **Firebase
   Installations API**. La clave va dentro de la app y cualquiera puede leerla: así no
   sirve para ninguna otra cosa de tu proyecto.

Sin estos pasos todo sigue funcionando con la comprobación de cada 15 minutos.

Muchos móviles (Xiaomi, Samsung, Huawei…) retrasan o cortan el trabajo en segundo plano
para ahorrar batería, y entonces los avisos solo llegan al abrir la app. En
*Más → Ajustes* hay una fila que dice si la app tiene esa restricción y, al tocarla,
pide quitarla.

La nota nueva se detecta comparando la consulta de calificaciones con la copia de la
anterior. Lo que aparece por primera vez no genera aviso de nota: eso es una actividad
nueva, y si contara, la primera sincronización avisaría del curso entero de golpe. El
total del curso también queda fuera, porque se mueve con cada nota y duplicaría el aviso.

Todo lo notificado queda en «Avisos», con un contador de no leídos en la campana de Inicio. Se
guardan los últimos cien y cada uno abre su actividad en Moodle.

## Faltas de asistencia

En los centros de Andalucía las faltas se llevan en **Séneca**, no en Moodle, y Séneca
no publica ninguna API: ni oficial ni documentada. Lo único que existe son los endpoints
internos de iPASEN, obtenidos por ingeniería inversa, que no están soportados, cambian
sin aviso y obligarían a guardar la contraseña de Séneca en el móvil.

Antes de dar eso por perdido, Ajustes incluye una comprobación que pregunta al Moodle del
centro qué funciones abre a la app (`core_webservice_get_site_info` devuelve la lista) y
busca las del módulo de asistencia. Hay institutos que lo tienen instalado, y en ese caso
las faltas se pueden leer por la misma vía que todo lo demás, con el token que ya existe
y sin credenciales nuevas.

El resultado se puede copiar como texto plano. El diagnóstico lleva el nombre del sitio,
la versión de Moodle y las funciones encontradas: **ningún token ni dato personal**.

### Leerlas de Séneca

Que no haya API no significa que no haya datos: la página de faltas de Séneca es una tabla
HTML corriente dentro de la sesión que el alumno abre. La app aprovecha eso sin pedir
credenciales:

1. Carga Séneca en un navegador incrustado **que no se muestra**. Si la sesión sigue viva
   —lo normal salvo la primera vez—, el alumno no llega a ver ninguna página web: solo un
   «Consultando tus faltas» y, acto seguido, sus tarjetas.
2. Busca en el menú la entrada «Faltas de asistencia» por su texto y la pulsa. Si no está,
   despliega «Seguimiento del curso»; y si tampoco está, abre el menú lateral, que en móvil
   viene plegado tras el icono de las tres rayas y cuyas entradas ni siquiera existen en la
   página hasta abrirlo. La hamburguesa no tiene texto, así que se reconoce por sus
   atributos, descartando los elementos grandes para no pulsar la barra entera. Séneca monta
   su interfaz con marcos, así que se recorren todos, no solo el documento principal.
3. Pone el desplegable «Mostrar» en «Todas»: sin eso se leerían solo algunas faltas.
4. Busca una tabla cuyos encabezados hablen de fecha y de ausencia. Se localiza por sus
   encabezados, nunca por su posición ni por un identificador interno: Séneca los genera
   por sesión.
5. Guarda las filas y las muestra agrupadas por asignatura, separando justificadas de
   injustificadas, con las mismas tarjetas que el resto de la app.

**Séneca solo se enseña cuando hay que identificarse**, que es lo que ocurre si no quedan ni
tabla ni menú que pulsar.

### La sesión caduca, y eso no lo arregla ninguna cookie

Séneca cierra la sesión por su cuenta y lo dice con todas las letras: «se ha agotado el
tiempo de sesión». Por eso la app puede, opcionalmente, guardar la cuenta y rellenar el
formulario igual que haría el alumno: cierra el aviso, escribe usuario y contraseña y envía.

Es lo único de la app que guarda una contraseña, así que:

- Se cifra con el **almacén de claves de Android**, no en preferencias normales. Si ese
  almacén no está disponible, no se guarda nada: antes eso que dejarla sin cifrar.
- Es **opcional** y se borra desde la misma tarjeta, o con «Borrar faltas y cerrar la sesión».
- Se intenta **como mucho dos veces por apertura**: una para cerrar el aviso y otra para
  enviar el formulario. Si Séneca vuelve a pedir acceso, se avisa y se para, porque insistir
  con una contraseña que no vale acaba bloqueando la cuenta del alumno.
- Los datos se inyectan en el guion **codificados como literal de JavaScript**, nunca pegados
  tal cual: una comilla o una barra en la contraseña romperían el código, y lo que rompe el
  código también puede ejecutarlo.

Séneca ata la sesión a dos cosas: sus cookies y la ruta `/seneca/nav/<algo>` que genera al
entrar. Por eso se guarda también la última página donde se encontró la tabla y se vuelve
directamente a ella, en lugar de empezar por la portada.

Las cookies de Séneca no llevan caducidad, así que el navegador incrustado las tira al
cerrarse la app y habría que identificarse en cada arranque. Para evitarlo se guardan en las
preferencias privadas y se reponen antes de cargar la página: la sesión continúa donde
estaba hasta que Séneca la caduca por su cuenta, y entonces —solo entonces— se vuelve a
pedir el acceso. Lo guardado equivale a una sesión abierta, **nunca a la contraseña**, y se
borra al desconectar.

### Días completos

Cuando se falta el día entero, Séneca lo apunta en **una sola fila**: «Día completo», sin
asignatura. Hasta la 2.7.1 esa fila se descartaba. Desde la 2.8:

1. Cada día completo sale en **Faltas → Días completos**, con su fecha y su estado. Si
   alguno está sin rellenar, arriba aparece un aviso.
2. Al tocarlo se elige qué clase había en cada tramo de ese día, o «Sin clase». Si la
   asignatura no está en la lista porque nunca has faltado a ella, se escribe con «Otra
   asignatura…».
3. **Nada cuenta hasta pulsar «Guardar».** Entonces cada clase suma una falta, con el
   mismo estado que el día completo, en su asignatura. Un tramo que ese día ya tiene su
   propia falta no se cuenta dos veces.

Para no empezar de cero, el formulario viene con una propuesta: el último día igual de la
semana que ya rellenaste o, si no hay, lo que se deduce de tus otras faltas. Por ejemplo, si
un miércoles de 10:15 a 11:15 faltaste a «Itinerario», esa es la clase de ese tramo. Lo
rellenado se guarda solo en el móvil y se puede cambiar o dejar sin rellenar desde la misma
ficha.

## Al volver a la aplicación

Entrar en la app es el momento en que se quiere ver lo último, así que ahí se refrescan
las actividades, las notas, las faltas y los avisos. Cada pantalla decide si le toca: si su
última carga correcta tiene menos de un minuto, no repite la consulta. Ese tope no es
cosmético —los cortafuegos de los centros cortan por exceso de peticiones seguidas y la
pantalla se quedaría vacía—, pero es lo bastante corto para que al abrir la app se vea el
estado real. Los contenidos de las asignaturas, que son respuestas largas y cambian poco, se
releen pasados quince minutos o al abrir una.

Las faltas solo se refrescan solas si hay una sesión de Séneca guardada. El refresco
trabaja en un navegador diminuto detrás de la lista: el alumno sigue viendo sus faltas
mientras tanto, con un indicador en la cabecera, y lo nuevo aparece solo cuando llega.

**El refresco automático nunca abre Séneca.** Si la sesión ha caducado, se deja un aviso con
un botón para entrar y ahí decide el alumno; quitarle de delante lo que estaba mirando para
plantarle un formulario es peor que no actualizar. Séneca solo ocupa la pantalla cuando el
acceso se pide a mano. Lo que aparezca de nuevo
se apunta además en «Avisos».

Si no se guarda la cuenta (ver arriba), la app **nunca ve la contraseña**: la sesión vive en las
cookies del navegador incrustado, y el botón «Borrar faltas y cerrar la sesión de Séneca» las elimina junto con
los datos guardados. Nada sale del teléfono.

Si Séneca cambia la página, el guion deja de encontrar la tabla y lo dice, mostrando los
encabezados que sí ha visto —solo los encabezados, nunca el contenido— para poder ajustarlo.

### Diagnóstico

Séneca no se puede probar sin un móvil con sesión abierta, así que la pantalla de faltas
lleva un desplegable con lo que la app vio en su último intento: cuántas cookies guardó y
cuántas seguían vivas, cuántas páginas cargó, hasta qué ruta llegó y si acabó pidiendo el
acceso. Se puede copiar como texto.

El diagnóstico lleva **solo nombres de cookies, nunca sus valores** —que son la sesión—, y la
ruta con su parte variable recortada, porque el identificador de sesión de Séneca viaja
dentro de la propia URL.

## Aprobada o suspensa

En «Notas», cada actividad sale en verde o en rojo según esté aprobada o suspensa: se
aprueba con la mitad de la nota máxima, así que un 1,80 sobre 2 es un aprobado. Para
decidirlo se usa, por orden:

| Orden | Fuente | Cuándo |
|---|---|---|
| 1 | Lo que marque el alumno | Ha elegido «Aprobada» o «Suspensa» en la ficha |
| 2 | La nota máxima que ponga el alumno | Moodle no la da, o la da mal |
| 3 | El porcentaje de Moodle | El libro de calificaciones lo publica (tiene en cuenta el mínimo) |
| 4 | La nota máxima de Moodle | Del libro de calificaciones o, si no se puede leer, de la propia tarea |
| 5 | Sobre 10 | No hay ningún dato; la fila lo dice: «sobre 10 (supuesto)» |

Tocar una nota abre su ficha, que explica de dónde sale el resultado y permite corregirlo.
Las notas con palabras («Apto», «No apto», «Insuficiente»…) también se entienden.

Lo que se corrige se guarda solo en el móvil —Moodle no se entera— y se borra al cerrar
sesión.

## Notas ocultas

Un profesor puede ocultar una nota en el libro de calificaciones, para siempre o hasta una
fecha, o no haberla publicado aún. En la web de Moodle el alumno ve «-». Desde la 2.10:

1. La app lee el libro de cada asignatura una vez por carga (para tareas y cuestionarios) y
   apunta qué notas tiene ocultas (`gradeishidden`, `gradehiddenbydate`).
2. Una nota es **oculta** si:
   - el libro la marca así (las «ocultas hasta una fecha» se listan con esa marca);
   - el libro **ni la lista** y la actividad se califica. Con la configuración por defecto de
     Moodle, una nota oculta del todo no sale en el libro del alumno, ni siquiera con «-»
     (desde la 2.10.1);
   - el libro la lista sin nota, pero la app la conoce por la propia actividad o por una
     carga anterior, de cuando aún se veía.

   Si el centro no deja leer el libro, no se puede saber y no se marca. En «Notas», el botón
   del final dice en cuántas asignaturas se lee el libro y qué notas ocultas ha visto.

   **El valor de una nota oculta solo llega si la cuenta puede verlo.** A un alumno, Moodle
   no le envía el número (solo «-» o nada), y la app no intenta saltarse ese permiso: la
   enseña como «Oculta». Con una cuenta que tenga `moodle/grade:viewhidden` (profesorado,
   administración), Moodle sí lo envía y sale en morado con su nota.
3. Se pinta en **morado**: la nota si se conoce y, si no, «Oculta». En «Notas» no cuenta como
   aprobada ni suspensa; el resumen enseña cuántas hay. En «Tareas» la nota dice «· oculta».
4. Cuando el profesor la publica, sale con su color (verde o rojo) y llega el aviso «Nota
   publicada», aunque la nota sea la misma que ya se veía en morado.

## Marcar como entregada

Un examen o una actividad sin nada que subir se queda en «No entregada» para siempre,
porque Moodle no ve ninguna entrega. En la ficha de cualquier actividad que no conste como
entregada hay un botón **Marcar como entregada**: a partir de ahí cuenta como entregada en
las listas, el resumen y los filtros, y no se recuerda su plazo. La marca se quita desde la
misma ficha, se guarda solo en el móvil y se borra al cerrar sesión.

## De dónde salen las asignaturas

La lista de asignaturas no se deduce de las actividades, sino de la matrícula
(`core_enrol_get_users_courses`). La diferencia importa cuando el centro añade una
asignatura nueva: hasta que alguien publique su primera tarea no aparecería en ninguna
actividad, y deducirla de ahí la haría invisible justo cuando más se quiere comprobar que
está.

Una asignatura sin nada dentro sale igual: en «Tareas» se puede elegir en el filtro y
explica que aún no tiene actividades, y en «Notas» aparece como «Todavía sin actividades
evaluables». Si el centro no responde a esa consulta se conserva la lista anterior, en vez
de quedarse sin asignaturas. Las que han terminado, o el alumno ha ocultado en Moodle, quedan
aparte al final de «Asignaturas».

## El autobús

Para quien viene de un pueblo, la pregunta diaria no es solo qué hay que entregar, sino si
da tiempo a coger el autobús. «Más › Horario» tiene por eso dos vistas, las clases y el
autobús, y la próxima salida sale también en Inicio.

Los horarios los escribe el alumno —no hay ninguna API de transporte que valga para todos
los pueblos— y se guardan en el móvil, así que funciona sin conexión. Se apuntan por
trayecto, porque la ida y la vuelta suelen tener horas y días distintos.

Arriba sale la próxima salida de todas las líneas, con cuánto falta, y en ámbar cuando
quedan quince minutos o menos. Debajo, las salidas de hoy de cada línea: las que ya han
pasado se apagan pero no se ocultan, porque sirven para hacerse una idea de la frecuencia.

Las horas se guardan como minutos desde medianoche, no como texto: así se ordenan y se
comparan sin volver a interpretarlas. Al escribirlas se acepta «7:15», «07.15» o «0715», y
lo que no sea una hora válida no llega a guardarse.

También se puede **adjuntar el horario en papel** —el PDF del ayuntamiento o una foto de la
parada— y verlo con el mismo visor con zoom que el horario de clase. Copiar decenas de horas
a mano no siempre compensa, y el papel recoge además lo que no cabe en una lista de horas:
los festivos, los refuerzos y las notas al pie. Se guarda aparte del horario de clase, así
que uno no pisa al otro.

## Cómo se clasifica cada actividad

1. **Entregada**: la entrega existe y su estado es `submitted`.
2. **No entregada**: no hay entrega y la fecha límite ya pasó.
3. **Pendiente**: el resto, incluidos los borradores (`draft`) sin enviar.

En la lista, lo que queda por hacer va agrupado por plazo con lo más próximo delante, y lo que
no tiene fecha límite, en su propio grupo al final. Lo ya pasado va por meses, con lo último
delante. Una tarea vencida que el profesor aún admite con retraso cuenta como pendiente, porque
todavía se puede entregar.

## Privacidad y seguridad

- **Contraseñas:** la de Moodle nunca pasa por la app con iDEA. Las de Séneca y Cisco
  solo se guardan si el alumno quiere, cifradas con el almacén de claves de Android,
  y solo se escriben en páginas de `juntadeandalucia.es`, `cisco.com` o `netacad.com`
  (se comprueba antes de meterlas en el guion y otra vez dentro de él). Sin almacén
  cifrado no se guardan.
- **Token de Moodle:** cifrado igual que las contraseñas, y solo se añade a archivos
  del propio centro por HTTPS; nunca a un enlace de otro dominio.
- **Sesiones de Séneca y NetAcad:** sus cookies equivalen a estar dentro, así que van
  cifradas igual que el token (hasta la 2.5 se guardaban en claro) y se reponen solo
  para HTTPS. No salen del móvil ni en copias de seguridad ni al cambiar de teléfono.
- **APK publicado:** no es depurable. Hasta la 2.5 lo era, y con el móvil conectado por
  USB se podía entrar en los datos de la app; la CI ya no publica uno que lo sea, ni uno
  firmado con la clave pública del repositorio.
- **Apuntes y anuncios guardados:** en ficheros propios de la app, sin el token en los
  enlaces. Los textos del profesorado se guardan sin guiones ni imágenes incrustadas, y solo se
  abren enlaces a páginas web, a correos y a ficheros del propio Moodle.
- **Widget:** enseña el nombre de las próximas entregas en la pantalla de inicio del móvil, y
  por eso solo está si el alumno lo pone. No pregunta nada a Moodle ni está exportado.
- **Otra persona en el mismo móvil:** al caducar la sesión se conservan las copias para no
  perderlas al volver a entrar, pero si entra otro alumno se borran antes. Y lo que Moodle
  conteste a una sesión ya cerrada no se guarda.
- **Componentes exportados:** solo dos, y CI falla si aparece otro: la pantalla principal
  (icono y vuelta del acceso de Moodle) y el receptor de Firebase, al que llama Google Play
  Services desde fuera y que protege un permiso que solo tiene Google. Desde la 2.8.1 se
  quitan los receptores de depuración de WorkManager y ProfileInstaller, y desde la 2.9 el
  servicio de trabajos de WorkManager deja de estar exportado: lo arranca el sistema, que no
  lo necesita.
- **Configuración pública** (URL y clave publicable de Supabase, configuración de Firebase):
  va en los recursos, como hace el plugin de google-services, y no como constantes de
  código. Ninguna es secreta; la clave de Firebase conviene restringirla en Google Cloud
  (ver «Avisos al instante»).
- **MD5 en el acceso por iDEA:** lo impone Moodle, que firma la vuelta del acceso móvil con
  `md5(url del sitio + passport)`. No protege nada de la app; solo comprueba que la
  respuesta corresponde a esta petición. MobSF lo marca; en MobSF se puede suprimir.
- **Pantallas de acceso:** donde se escriben contraseñas o tokens no se pueden hacer
  capturas ni grabar la pantalla, y otra app no puede colarse en la tarea de esta para
  poner delante un acceso falso (`taskAffinity` vacío).
- **Red:** sin tráfico en claro en toda la app (`seguridad_red.xml`).
- **Avisos de los grupos (Firebase):** el texto del mensaje viaja en el aviso por los
  servidores de Google hasta los móviles de los miembros del grupo, y a nadie más. La
  cuenta de servicio que los firma solo está en los secretos de Supabase; los móviles
  apuntados no se pueden leer desde la app.
- **Navegadores de Séneca y NetAcad:** sin acceso a ficheros del móvil, y se destruyen
  al salir de su pantalla. El de Séneca no sigue enlaces ni redirecciones a webs que no
  sean de la Junta, y solo recuerda páginas de `seneca.juntadeandalucia.es`.
- **Enlaces que manda el servidor** (actividades, notas, avisos): solo se abren si son
  páginas web. Un adjunto que diga ser una aplicación no abre el instalador.
- **Grupos:** como mucho 20 mensajes por minuto y 30 exámenes por hora por persona, para
  que nadie con el código pueda inundar el chat ni los avisos de los demás.
- **Archivos compartidos:** el `FileProvider` solo expone las carpetas de adjuntos y
  de actualización, no la caché entera.
- **Actualizaciones:** solo se bajan de las releases de este repositorio, se comprueba
  la huella SHA-256 que publica GitHub, el archivo no se da por bueno hasta que está
  completo y solo se instala si es esta misma app.
- **Cerrar sesión** borra el token, las copias de tareas, notas, apuntes y anuncios, lo
  corregido a mano de las notas y lo marcado como entregado, los adjuntos, el historial de
  avisos y las notificaciones de la barra, y vacía el widget.
  Séneca, NetAcad y los grupos se desconectan desde su propia pantalla, y cada uno
  borra solo lo suyo.

### Lo que no se puede arreglar desde la app

- **Acceso con iDEA:** Moodle devuelve el token a la app por un enlace `moodlemobile://`,
  que es el de la app oficial. Si en el móvil hubiera otra app que también lo atienda,
  Android pregunta con cuál abrirlo: hay que elegir esta. La respuesta lleva una firma
  que impide que nadie le cuele a la app un token ajeno, pero no evita que otra app,
  si se la elige, reciba el propio.
- **Un móvil con root o con malware con permisos de accesibilidad** puede leer lo que
  hay en pantalla o en los datos de cualquier app. El cifrado protege lo guardado
  frente a copias del almacenamiento, no frente a quien controla el sistema.

## Compilar

### Con Android Studio

1. Clona el repositorio y ábrelo en Android Studio (Ladybug o superior).
2. Espera a que Gradle sincronice.
3. Ejecuta con `Run > Run 'app'` o genera el APK con `Build > Build APK(s)`.

### Desde la terminal

```bash
./gradlew test          # tests unitarios
./gradlew assembleDebug   # para probar: app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease # la que se publica (no depurable): app/build/outputs/apk/release/
```

### Sin instalar nada

Cada push a `main` compila el APK y lo publica como
[release](../../releases/latest). La propia app comprueba al abrirse si hay una
versión más reciente y ofrece descargarla e instalarla sin salir de ella.

Sin secretos de firma, el APK se firma con la `debug.keystore` incluida en el
repositorio. No protege nada —su contraseña es pública—, pero mantiene la firma
estable entre compilaciones: sin ella Android rechazaría instalar una
actualización sobre la versión anterior.

#### Firmar con una clave propia

Con la clave pública cualquiera podría firmar un APK que Android aceptase como
actualización. El workflow firma con una clave propia si encuentra estos secretos
en *Settings → Secrets and variables → Actions*:

| Secreto | Contenido |
|---|---|
| `FIRMA_BASE64` | El almacén `.jks` en Base64 (`base64 -w0 firma.jks`) |
| `FIRMA_CLAVE_ALMACEN` | Contraseña del almacén |
| `FIRMA_ALIAS` | Alias de la clave |
| `FIRMA_CLAVE` | Contraseña de la clave |

```bash
keytool -genkeypair -v -keystore firma.jks -alias actividades \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 firma.jks > firma.b64   # su contenido va en FIRMA_BASE64
```

**Cambiar de clave no obliga a desinstalar.** Con los secretos puestos, el workflow
firma con `.github/firmar-con-rotacion.sh`: el APK lleva la clave de depuración y la
nueva, y una *cadena de rotación* (APK Signature Scheme v3) que dice «la antigua
autoriza a la nueva». Android 9 o superior actualiza conservando los datos, y la clave
antigua —pública— no puede volver a colar un APK sobre una instalación ya actualizada
porque la cadena no le deja «volver atrás». Hasta la 2.8.1, Android 8 no entendía la
cadena y seguía viendo la clave antigua. Desde la 2.9 la app pide Android 10, así que el APK
lleva solo la firma v3 con la clave nueva y la cadena: la clave antigua ya no firma nada. El
script comprueba según el minSdk qué firmas hacen falta, y siempre que la cadena esté.

Cada ejecución del workflow prueba el mecanismo con una clave desechable, y la
versión publicada con la clave de verdad se comprueba con `apksigner verify`.

Guarda el `.jks` y su contraseña fuera del repositorio, en un gestor de contraseñas:
si se pierden no se podrán publicar actualizaciones que Android acepte sobre las ya
instaladas.

## Requisitos

- Android 10 (API 29) o superior. Desde la 2.9: por debajo no llegan parches de seguridad
  y Android 8 no aplica la cadena de rotación de firma.
- JDK 17 para compilar
- El centro debe tener habilitados los servicios web de Moodle y el servicio móvil

## Estructura

```
app/src/main/java/com/asir/moodleactividades/
├── AppActividades / Dependencias.kt   Construye todo en un sitio: repositorios y ViewModels
├── MainActivity.kt                    Arranque, enlace de iDEA y acceso o app
├── data/          Moodle (net/), Séneca (seneca/), NetAcad (netacad/), grupos (grupos/),
│                  almacenes locales y preferencias cifradas
├── domain/        Lógica pura: clasificar, agenda, estadísticas, detectar cambios… (con tests)
├── notificaciones/ Trabajo periódico y notificaciones
├── widget/        El widget de próximas entregas
└── ui/
    ├── PantallaPrincipal.kt  Barra inferior, sección elegida y fichas que se abren sobre cualquiera
    ├── navegacion/           Secciones, recorrido («atrás») y barra
    ├── componentes/          Sistema de diseño: cabecera, tarjeta, avisos, filas, calendario…
    ├── theme/                Colores, el de cada asignatura, tonos de estado, tipografía y formas
    └── inicio/, actividades/, asignaturas/, notas/, mas/, avisos/, faltas/, horario/,
        bus/, grupos/, netacad/, ajustes/, acercade/, login/
```

Cada pantalla se divide en dos: `XxxScreen`, que conecta con su ViewModel, y
`XxxContenido`, que solo pinta un estado y avisa de lo que se toca. Así se puede
pintar cualquier pantalla con datos de ejemplo, que es lo que hacen las capturas.

### Diseño y capturas

Un solo acento azul, grises fríos y cinco tonos de estado (neutro, información,
éxito, aviso, peligro) que se usan igual en todas las pantallas, con modo claro y
oscuro. Los componentes comunes están en `ui/componentes/Diseno.kt`.

Los colores de las asignaturas están comprobados para que se distingan también con
daltonismo y tengan contraste en claro y en oscuro.

CI pinta cada pantalla con [Roborazzi](https://github.com/takahirom/roborazzi) y Robolectric
(`CapturasTest.kt`) y publica los PNG en la rama [`capturas`](../../tree/capturas). En local:

```bash
./gradlew testDebugUnitTest -Proborazzi.test.record=true -Pcapturas=true --tests '*CapturasTest*'
# quedan en app/build/capturas/
```

### Pruebas de la app entera

`AppIntegracionTest.kt` abre la app en Robolectric contra un Moodle de mentira, que contesta
con la forma de las respuestas de Moodle 4: entra, recorre las pantallas, toca las
notificaciones y comprueba lo que se guarda y lo que se avisa. Como las capturas, va aparte de
los tests normales:

```bash
./gradlew testDebugUnitTest -Proborazzi.test.record=true -Pcapturas=true --tests '*AppIntegracionTest*'
```

### Informe de tu Moodle

Cada centro monta Moodle a su manera. *Más → Ajustes → Informe de tu Moodle* resume cómo está
el tuyo: versión, qué funciones abre, qué tipos de recursos y de notas hay en cada asignatura y
qué falla. Sale **sin nombres, notas, enlaces ni datos de nadie**, para poder copiarlo y
enseñarlo cuando algo no aparece en la app.

## Limitaciones conocidas

- Los estados «entregada/no entregada» son exactos para tareas (`mod_assign`) y
  cuestionarios (`mod_quiz`). Las demás actividades del calendario aparecen como
  pendientes mientras Moodle las marque como acción requerida.
- Si el centro usa SSO y no permite generar tokens, la app no puede acceder.
- Las tareas de grupo usan la entrega del grupo cuando existe.

## Trabajos de Cisco NetAcad

**Más → NetAcad** (y el acceso de Inicio) abre los trabajos de netacad.com clasificados como los
de Moodle: pendientes, fuera de plazo y hechos, agrupados por plazo.

Cisco **no publica ninguna API para alumnos**, así que se hace como con Séneca: se lee la
página dentro de la sesión que abre el propio alumno.

1. La primera vez se abre NetAcad a la vista. El alumno entra con su correo y contraseña de
   Cisco —el botón de Google no funciona dentro de apps, por política de Google— y abre la
   página de calificaciones de su curso.
2. La app reconoce sola que en esa página hay trabajos, los lee y **recuerda la página**. Si
   el alumno tiene varios cursos, abre cada uno y se aprenden todos (hasta seis).
3. A partir de ahí, «Actualizar» recorre esas páginas en un navegador que no se ve.

El guion no busca identificadores internos, que cambian con cada versión de la web: reconoce
tablas por sus cabeceras, rejillas con roles ARIA y tarjetas por su texto, en español y en
inglés. Con dos fechas en una tarjeta se queda la que va tras «vence» o «due», no la de
apertura. Todo lo que es interpretar —fechas en cualquier formato, `05/12` día-mes o mes-día,
estados como «Incomplete» que contienen «complete»— está en Kotlin, con pruebas; el guion
solo recoge texto, y se prueba aparte con jsdom en CI.

**La contraseña de Cisco nunca pasa por la app.** Solo se conservan las cookies de
netacad.com, como con Séneca; las de id.cisco.com, que son la identidad de Cisco para todos
sus servicios, no se copian. «Desconectar» cierra las dos y borra lo guardado.

### Entrar solo cuando caduca la sesión

En **⋮ → Cuenta de Cisco** se puede guardar el correo y la contraseña de Cisco. Cuando la
sesión caduca, la app hace el acceso ella sola —primero el correo y luego la contraseña,
que Cisco los pide en dos pantallas— y sigue leyendo.

- La contraseña se guarda **cifrada** con el almacén de claves de Android, igual que la de
  Séneca. Si el móvil no lo permite, no se guarda.
- **Solo se escribe en páginas de `cisco.com` y `netacad.com`**. Se comprueba antes de
  inyectar nada y otra vez dentro del guion, así que una página ajena no llega a recibirla.
- Nunca pulsa «Go back», «Reset password» ni «Sign in with Google».
- Como mucho **dos envíos** de contraseña. Si Cisco dice que es incorrecta, se para y no
  vuelve a probar sola, para no bloquear la cuenta.
- Si Cisco pide **verificación en dos pasos**, eso no se puede automatizar: se avisa y se
  entra a mano.
- «Desconectar» borra también la cuenta guardada.

Limitaciones:

- No hay avisos en segundo plano de NetAcad: leerlo necesita un navegador, y eso solo existe
  con la pantalla abierta. Lo nuevo sí se apunta en «Avisos» al actualizar.
- Si Cisco rehace su web y el guion deja de reconocerla, la pantalla lo dice y enseña las
  cabeceras y títulos que sí vio —nunca datos personales— para poder ajustarlo.

## Grupos: chat y calendario de exámenes

**Más → Grupos** permite crear un grupo para la clase, pasar su **código de invitación** y,
dentro, tener un **chat** y un **calendario de exámenes** compartido. Los exámenes salen también
en Inicio, en el calendario de Tareas y en el widget.

- Cada móvil entra con una **cuenta anónima**: nadie da correo ni nombre real. En cada grupo
  se elige un **apodo**, que es lo único que ven los demás.
- El código son 8 caracteres (`ABCD-EF23`) del alfabeto de Crockford: sin I, L, O ni U, que
  se confunden al dictarlo. Si alguien escribe una O se entiende 0, y una I o una L, 1.
- En el calendario cualquiera del grupo apunta un examen (asignatura, día, hora opcional y
  notas). Lo puede borrar quien lo puso o quien lleva el grupo.
- Quien crea el grupo lo lleva: puede cambiar el código (el anterior deja de servir),
  expulsar y eliminarlo. Si se va, el grupo pasa al miembro más antiguo.

### Seguridad

El servidor es un proyecto de **Supabase** (PostgreSQL). La clave que lleva la app es la
pública, y la puede leer cualquiera que abra el APK: **lo que protege los grupos son las
reglas de `supabase/esquema.sql`** (Row Level Security), no el secreto de la clave.

- Nadie ve un grupo, su chat ni su calendario si no es miembro, y solo se es miembro
  entrando con el código.
- Las altas y bajas solo van por funciones del servidor. Lo que el cliente puede escribir
  está recortado por columnas: nadie firma como otro, cambia la hora de un mensaje, se pasa
  a otro grupo ni se nombra creador.
- La **clave secreta** (`service_role` / `sb_secret_…`) se salta todas las reglas. El build
  **se niega a compilar** si se pone esa en vez de la pública.
- Las reglas se prueban en CI contra un PostgreSQL de verdad (`supabase/pruebas/`), con
  tres usuarios que intentan todo lo que no deberían poder hacer.

Los mensajes no van cifrados de extremo a extremo: están en la base de datos de Supabase,
en la región que se elija al crear el proyecto (conviene una de la UE).

### Poner en marcha el servidor (una vez)

1. Crea un proyecto en [supabase.com](https://supabase.com) (plan gratuito), en una región
   de la UE.
2. **Authentication → Sign In / Providers**: activa *Allow anonymous sign-ins*.
3. **SQL Editor**: pega el contenido de `supabase/esquema.sql` y ejecútalo. Se puede volver
   a ejecutar para actualizarlo.
4. **Project Settings → API**: copia la *Project URL* y la clave **pública** (*anon* o
   *publishable*). Nunca la *service_role* ni la *secret*.
5. Ponlas en `gradle.properties`:

   ```properties
   supabase.url=https://xxxxxxxx.supabase.co
   supabase.clave=sb_publishable_...
   ```

   o como secretos del repositorio `SUPABASE_URL` y `SUPABASE_CLAVE` (Settings → Secrets
   and variables → Actions), y vuelve a compilar.

### Que el servidor no se pause

El plan gratuito de Supabase **pausa el proyecto tras 7 días sin actividad**, y entonces
los grupos dejan de funcionar hasta reactivarlo a mano. Para evitarlo,
`.github/workflows/latido.yml` llama cada 3 días a la función `latido()` del esquema, que
solo devuelve la hora del servidor. De paso comprueba que el acceso anónimo sigue
activado y que las tablas no se pueden leer sin sesión.

- Si falla, **GitHub avisa por correo**: el proyecto se ha pausado o algo ha cambiado.
- GitHub desactiva las tareas programadas tras 60 días sin commits, que es justo el verano.
  Por eso la tarea se reactiva a sí misma en cada ejecución.
- Se puede lanzar a mano en Actions → *Latido de Supabase* → *Run workflow*.

El chat pregunta por mensajes nuevos cada 4 segundos, **solo con el chat abierto y la app
a la vista**. No hay notificaciones de mensajes con la app cerrada.
