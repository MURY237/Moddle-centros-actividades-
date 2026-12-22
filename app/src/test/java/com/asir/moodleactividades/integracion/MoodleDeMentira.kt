package com.asir.moodleactividades.integracion

import com.asir.moodleactividades.data.net.MoodleClient
import com.asir.moodleactividades.data.net.ServidorDePrueba
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.util.Collections

/**
 * Un Moodle con dos asignaturas y una terminada, que contesta con la forma de las respuestas
 * de Moodle 4, sueltas o agrupadas. Lo que se le cambia entre dos cargas es lo que la app
 * tiene que contar como nuevo.
 */
class MoodleDeMentira(private val ahora: Long) {

    private val dia = 86_400L

    var materialNuevo = false
    var anuncioNuevo = false
    var notaDeAcl = "-"
    var sinLotes = false

    /** Dos exámenes que se llaman igual: el cuestionario y otro puesto a mano, sin enlace. */
    var notasRepetidas = false

    /** Un tema con otro dentro, como desde Moodle 4.5. */
    var conSubseccion = false

    /** Quién es el alumno del token con el que se entra. */
    var idAlumno = 5

    /** Se llama con cada función pedida, antes de contestar. */
    var alPedir: (String) -> Unit = {}

    /** Cada función pedida, suelta o dentro de un lote. */
    val pedidas: MutableList<String> = Collections.synchronizedList(mutableListOf())
    val peticiones: MutableList<String> = Collections.synchronizedList(mutableListOf())

    private val servidor = ServidorDePrueba(::contestar)
    val url: String get() = "http://127.0.0.1:${servidor.puerto}/"

    fun parar() = servidor.parar()

    private fun contestar(campos: Map<String, String>): String? {
        val funcion = campos["wsfunction"] ?: return null
        peticiones += funcion
        if (funcion != MoodleClient.FUNCION_LOTES) {
            return responder(funcion) { nombre -> campos[nombre] ?: campos["$nombre[0]"] }
        }
        if (sinLotes) return error("accessexception")
        return buildJsonObject {
            put("responses", buildJsonArray {
                var indice = 0
                while ("requests[$indice][function]" in campos) {
                    val argumentos = Json.parseToJsonElement(campos.getValue("requests[$indice][arguments]")).jsonObject
                    val texto = responder(campos.getValue("requests[$indice][function]")) { (argumentos[it] as? JsonPrimitive)?.contentOrNull }
                    val fallo = (Json.parseToJsonElement(texto) as? JsonObject)?.containsKey("exception") == true
                    add(buildJsonObject {
                        put("error", fallo)
                        put(if (fallo) "exception" else "data", texto)
                    })
                    if (fallo) break
                    indice++
                }
            })
        }.toString()
    }

    private fun error(codigo: String) = """{"exception":"moodle_exception","errorcode":"$codigo","message":"No se puede"}"""

    private fun responder(funcion: String, argumento: (String) -> String?): String {
        pedidas += funcion
        alPedir(funcion)
        return when (funcion) {
            "core_webservice_get_site_info" ->
                """{"sitename":"IES de Prueba","username":"lucia","fullname":"LUCÍA FERNÁNDEZ GARCÍA","userid":$idAlumno,"release":"4.1.9",
                    "functions":[{"name":"core_course_get_contents","version":"1"}]}"""

            "core_enrol_get_users_courses" -> """
                [{"id":11,"shortname":"PAR","fullname":"Planificación y Administración de Redes","progress":48.0,"enddate":0,"hidden":false,"format":"topics"},
                 {"id":12,"shortname":"GBD","fullname":"Gestión de Bases de Datos &amp; SQL","progress":null,"enddate":0,"hidden":false,"format":"topics"},
                 {"id":9,"shortname":"FOL","fullname":"FOL 2025","progress":100,"enddate":${ahora - 90 * dia},"hidden":false,"format":"topics"}]"""

            "core_course_get_contents" -> if (argumento("courseid") == "11") contenidoDeRedes() else CONTENIDO_DE_BASES

            "mod_assign_get_assignments" -> """
                {"courses":[{"id":11,"fullname":"Planificación y Administración de Redes","shortname":"PAR","assignments":[
                    {"id":301,"cmid":104,"course":11,"name":"Práctica 3: VLAN","duedate":${ahora + 3 * dia},"cutoffdate":0,"allowsubmissionsfromdate":0,"grade":10,
                     "intro":"<p>Configura <b>tres VLAN</b>.</p>","introattachments":[]},
                    {"id":302,"cmid":105,"course":11,"name":"Práctica 4: ACL","duedate":${ahora - dia},"cutoffdate":${ahora + 4 * dia},"allowsubmissionsfromdate":0,"grade":10,"intro":""}]},
                  {"id":12,"fullname":"Gestión de Bases de Datos &amp; SQL","shortname":"GBD","assignments":[
                    {"id":303,"cmid":205,"course":12,"name":"Consultas GROUP BY","duedate":${ahora - 10 * dia},"cutoffdate":0,"allowsubmissionsfromdate":0,"grade":10,"intro":"<p>Subconsultas</p>"}]}],
                 "warnings":[]}"""

            "mod_assign_get_submission_status" -> when (argumento("assignid")) {
                "303" -> """
                    {"lastattempt":{"submission":{"id":1,"attemptnumber":0,"timemodified":${ahora - 11 * dia},"status":"submitted","gradingstatus":"graded",
                        "plugins":[{"type":"file","name":"Archivos","fileareas":[{"area":"submission_files","files":[
                          {"filename":"consultas.sql","filepath":"/","filesize":900,"fileurl":"${url}webservice/pluginfile.php/1/consultas.sql","timemodified":1,"mimetype":"text/plain"}]}]}]},
                      "submissionsenabled":true,"locked":false,"graded":true,"extensionduedate":0},
                     "feedback":{"grade":{"grade":"8.50"},"gradefordisplay":"8,50&nbsp;/&nbsp;10,00","gradeddate":${ahora - 9 * dia},
                        "plugins":[{"type":"comments","editorfields":[{"name":"comments","text":"<p>Muy bien las subconsultas.</p>","format":1}]}]}}"""
                "301" -> """{"lastattempt":{"submission":{"timemodified":0,"status":"new"},"graded":false,"extensionduedate":${ahora + 5 * dia}}}"""
                else -> """{"lastattempt":{"submission":{"timemodified":0,"status":"new"},"graded":false,"extensionduedate":null}}"""
            }

            "mod_assign_get_grades" -> """{"assignments":[],"warnings":[]}"""

            "mod_quiz_get_quizzes_by_courses" -> """
                {"quizzes":[{"id":401,"course":11,"coursemodule":107,"name":"Cuestionario de repaso","intro":"","timeopen":0,"timeclose":${ahora + 6 * 3600},
                    "timelimit":1800,"attempts":2,"grade":10}],"warnings":[]}"""

            "mod_quiz_get_user_attempts" -> """{"attempts":[],"warnings":[]}"""

            "gradereport_user_get_grade_items" -> when (argumento("courseid")) {
                "12" -> """
                {"usergrades":[{"courseid":12,"userid":5,"gradeitems":[
                    {"id":1,"itemname":"Consultas GROUP BY","itemtype":"mod","itemmodule":"assign","iteminstance":303,"cmid":205,"grademax":10,"gradeformatted":"8,50",
                     "percentageformatted":"85,00 %","gradedategraded":${ahora - 9 * dia},"gradeishidden":false},
                    {"id":2,"itemname":"Examen oral","itemtype":"manual","itemmodule":null,"grademax":10,"gradeformatted":"4,00","percentageformatted":"40,00 %","gradedategraded":${ahora - 3 * dia}},${if (notasRepetidas) REPETIDAS.replace("HOY", ahora.toString()).replace("SITIO", url) else ""}
                    {"id":3,"itemname":null,"itemtype":"course","grademax":10,"gradeformatted":"6,25","percentageformatted":"62,50 %"}]}]}"""
                "11" -> """
                {"usergrades":[{"courseid":11,"userid":5,"gradeitems":[
                    {"id":4,"itemname":"Práctica 4: ACL","itemtype":"mod","itemmodule":"assign","iteminstance":302,"cmid":105,"grademax":10,"gradeformatted":"$notaDeAcl",
                     "percentageformatted":"-","gradedategraded":${ahora - 60}},
                    {"id":5,"itemname":null,"itemtype":"course","grademax":10,"gradeformatted":"-"}]}]}"""
                else -> """{"usergrades":[{"courseid":9,"userid":5,"gradeitems":[
                    {"id":8,"itemname":null,"itemtype":"course","grademax":10,"gradeformatted":"7,80","percentageformatted":"78,00 %"}]}]}"""
            }

            "core_calendar_get_action_events_by_timesort" -> """{"events":[],"firstid":0,"lastid":0}"""

            "mod_forum_get_forums_by_courses" -> """
                [{"id":61,"course":11,"type":"news","name":"Avisos","cmid":100},{"id":62,"course":11,"type":"general","name":"Dudas","cmid":110},
                 {"id":63,"course":12,"type":"news","name":"Avisos","cmid":200}]"""

            "mod_forum_get_forum_discussions" -> if (argumento("forumid") == "61") anunciosDeRedes() else """{"discussions":[],"warnings":[]}"""

            else -> error("invalidrecord")
        }
    }

    private fun contenidoDeRedes(): String {
        val nuevo = """
            ,{"id":106,"url":"${url}mod/resource/view.php?id=106","name":"Apuntes de ACL","modname":"resource","uservisible":true,"completion":0,
              "contents":[{"type":"file","filename":"acl.pdf","filesize":1100000,"fileurl":"${url}webservice/pluginfile.php/9/acl.pdf","timemodified":${ahora - 60},"mimetype":"application/pdf"}]}"""
        return """
            [{"id":1,"name":"General","summary":"","section":0,"uservisible":true,"modules":[
                {"id":100,"url":"${url}mod/forum/view.php?id=100","name":"Avisos","modname":"forum","uservisible":true,"completion":0,"completiondata":[]}]},
             {"id":2,"name":"UD3. VLAN","summary":"<p>Conmutación en capa 2</p>","section":1,"uservisible":true,"modules":[
                {"id":102,"url":"${url}mod/resource/view.php?id=102","name":"Apuntes de VLAN","modname":"resource","uservisible":true,"completion":1,"completiondata":{"state":1},
                 "contents":[{"type":"file","filename":"vlan.pdf","filesize":2400000,"fileurl":"${url}webservice/pluginfile.php/8/vlan.pdf","timemodified":100,"mimetype":"application/pdf"}]},
                {"id":104,"url":"${url}mod/assign/view.php?id=104","name":"Práctica 3: VLAN","modname":"assign","uservisible":true,"completion":1,"completiondata":{"state":0}},
                {"id":108,"name":"Examen de la UD3","modname":"quiz","uservisible":false,"availabilityinfo":"Disponible desde <b>enero</b>","completion":0}${if (materialNuevo) nuevo else ""}${if (conSubseccion) SUBSECCION else ""}]}]"""
    }

    private fun anunciosDeRedes(): String {
        val viejo = """{"id":1,"discussion":500,"name":"Bienvenida","subject":"Bienvenida","message":"<p>Hola a todos</p>","userfullname":"Marta Ruiz","created":${ahora - 60 * dia},"numreplies":0,"pinned":false}"""
        val nuevo = """{"id":2,"discussion":501,"name":"Cambio de fecha del examen","subject":"Cambio de fecha del examen",
            "message":"<p>El examen pasa al <b>jueves</b>.</p>","userfullname":"Marta Ruiz","created":${ahora - 120},"numreplies":0,"pinned":false}"""
        return """{"discussions":[${if (anuncioNuevo) "$nuevo," else ""}$viejo],"warnings":[]}"""
    }

    private companion object {
        /** Cierra el tema en el que va y abre otro: así las manda Moodle. */
        const val SUBSECCION = """
            ,{"id":111,"instance":7,"name":"Ampliación","modname":"subsection","uservisible":true}]},
             {"id":3,"name":"Ampliación","summary":"<p>Para quien quiera más.</p>","section":2,"uservisible":true,"component":"mod_subsection","itemid":7,"modules":[
                {"id":112,"name":"VLAN privadas","modname":"url","contents":[{"type":"url","filename":"VLAN","fileurl":"https://www.cisco.com/pvlan"}]}"""

        const val REPETIDAS = """
            {"id":6,"itemname":"Consultas GROUP BY","itemtype":"mod","itemmodule":"quiz","iteminstance":409,"cmid":299,"grademax":7,"gradeformatted":"3,00","percentageformatted":"","gradedategraded":HOY},
            {"id":7,"itemname":"Examen oral","itemtype":"manual","itemmodule":null,"grademax":10,"gradeformatted":"9,00","percentageformatted":"90,00 %","gradedategraded":HOY},"""

        const val CONTENIDO_DE_BASES = """
            [{"id":21,"name":"SQL","summary":"","section":1,"uservisible":true,"modules":[
                {"id":205,"name":"Consultas GROUP BY","modname":"assign","uservisible":true,"completion":0}]}]"""
    }
}
