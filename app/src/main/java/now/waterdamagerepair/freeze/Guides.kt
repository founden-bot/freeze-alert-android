package now.waterdamagerepair.freeze

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun Prepare(app: App, h: Home?, w: Words) {
    val steps = listOf(
        w("Find the main water shutoff. Keep the path to it clear.",
            "Localiza la llave de paso principal y deja libre el acceso."),
        w("Keep the heat steady overnight. If you leave, keep it at 55°F or higher.",
            "Mantén la calefacción estable por la noche. Si sales de casa, déjala a 55°F o más."),
        w("Close garage doors if water pipes run through the garage.",
            "Cierra las puertas del garaje si pasan tuberías por allí."),
        w("Open cabinets under sinks to let warm air in. Move cleaners out of children's reach.",
            "Abre los armarios bajo los lavabos para que entre el aire caliente. Aleja los productos de limpieza de los niños."),
        w("In extreme cold, let cold water drip from a faucet fed by exposed pipes if local rules allow.",
            "Si hace mucho frío y las normas locales lo permiten, deja gotear el agua fría de un grifo conectado a tuberías expuestas.")
    )
    var temporary by rememberSaveable { mutableIntStateOf(0) }
    Heading(w("Before a freeze", "Antes de una helada"))
    if (h != null) {
        Text(h.place.title, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(h.valve, { note -> app.change(h.id) { it.copy(valve = note.take(200)) } },
            modifier = Modifier.fillMaxWidth(), maxLines = 4,
            label = { Text(w("Where is the shutoff?", "¿Dónde está la llave de paso?")) },
            supportingText = { Text(w("Saved on this phone for the Pipe burst tab.",
                "Se guarda en este teléfono para la pestaña Rotura.")) })
    } else Detail(w("Add a ZIP code in Forecast to save your checklist and shutoff note.",
        "Añade un código postal en Pronóstico para guardar tu lista y la ubicación de la llave de paso."))
    CardBody {
        steps.forEachIndexed { i, step ->
            val tick = 1 shl i
            val checked = h?.checked?.contains(i) ?: (temporary and tick != 0)
            Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { on ->
                if (h == null) temporary = temporary xor tick
                else app.change(h.id) { it.copy(checked = if (on) it.checked + i else it.checked - i) }
            }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked, null)
                Spacer(Modifier.width(13.dp))
                Text(step)
            }
        }
        TextButton(onClick = {
            if (h == null) temporary = 0 else app.change(h.id) { it.copy(checked = emptySet()) }
        }) { Text(w("Reset checklist", "Reiniciar lista")) }
    }
    Detail(w("Based on American Red Cross guidance on frozen pipes. Follow your local utility’s instructions.",
        "Basado en la guía de la Cruz Roja Americana sobre tuberías congeladas. Sigue las instrucciones del servicio local de agua."))
}

@Composable
fun Burst(h: Home?, w: Words) {
    val context = LocalContext.current
    var frozen by rememberSaveable { mutableStateOf(false) }
    var noBrowser by remember { mutableStateOf(false) }
    Heading(if (frozen) w("Little or no water", "Sale poca agua o nada") else w("Water is leaking", "Hay una fuga de agua"))
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        FilterChip(!frozen, { frozen = false }, label = { Text(w("Burst", "Rotura")) })
        FilterChip(frozen, { frozen = true }, label = { Text(w("Frozen", "Congelación")) })
    }
    Text(w("If anyone is in danger, leave and call 911. Stay out of standing water. Keep clear of wet outlets, appliances and electrical panels.",
        "Si hay peligro, sal y llama al 911. No entres en agua estancada. Aléjate de enchufes, aparatos y paneles eléctricos mojados."),
        fontWeight = FontWeight.SemiBold)
    if (h != null && h.valve.isNotBlank()) CardBody {
        Detail(w("Your shutoff note · ${h.place.zip}", "Tu nota de la llave de paso · ${h.place.zip}"))
        Text(h.valve)
    }
    val steps = if (!frozen) listOf(
        w("If you can safely reach the main water valve, close it. Never force it. Otherwise call the water utility or a plumber.",
            "Si puedes llegar sin peligro a la llave principal de agua, ciérrala sin forzarla. Si no, llama al servicio de agua o a un plomero."),
        w("Call a plumber to repair the break. If you rent, notify your landlord or building manager right away.",
            "Llama a un plomero para reparar la rotura. Si alquilas, avisa enseguida al propietario o al administrador."),
        w("From a safe spot, photograph the damage and contact your insurer. Arrange cleanup promptly.",
            "Desde un lugar seguro, toma fotos de los daños y contacta a tu aseguradora. Organiza la limpieza cuanto antes.")
    ) else listOf(
        w("If you see a leak, follow the burst pipe steps instead. Water can start leaking as ice melts.",
            "Si ves una fuga, sigue los pasos de Rotura. Puede salir agua al derretirse el hielo."),
        w("Keep the affected faucet open. If the pipe is accessible and intact, use towels soaked in warm water. Never use an open flame.",
            "Deja abierto el grifo afectado. Si la tubería está accesible e intacta, usa toallas empapadas en agua tibia. Nunca uses una llama."),
        w("If you cannot locate or safely thaw the pipe, call a licensed plumber. Check other faucets as well.",
            "Si no puedes localizar o descongelar la tubería sin peligro, llama a un plomero con licencia. Revisa también los demás grifos.")
    )
    CardBody {
        steps.forEachIndexed { i, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text((i + 1).toString(), fontWeight = FontWeight.Bold)
                Text(step)
            }
        }
    }
    Button(onClick = {
        val link = helpUrl(h?.place, w.es)
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
        catch (_: ActivityNotFoundException) { noBrowser = true }
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(w("Repair help and costs", "Ayuda y costos de reparación"))
        Spacer(Modifier.width(10.dp))
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
    }
    if (noBrowser) Text(w("No web browser found.", "No se encontró un navegador."))
    Detail(if (h != null) w("Opens waterdamagerepair.now with ZIP code ${h.place.zip} in your browser.",
        "Abre waterdamagerepair.now en tu navegador con el código postal ${h.place.zip}.")
        else w("Opens waterdamagerepair.now in your browser.", "Abre waterdamagerepair.now en tu navegador."))
    Detail(w("Freeze Alert is not an emergency service.", "Freeze Alert no es un servicio de emergencias."))
}

@Composable
fun About(w: Words) {
    val context = LocalContext.current
    var noBrowser by remember { mutableStateOf(false) }
    Heading(w("About Freeze Alert", "Acerca de Freeze Alert"))
    Text(w("An independent app from WaterDamageRepair.Now. We do not represent any government agency.",
        "Aplicación independiente de WaterDamageRepair.Now. No representamos a ninguna agencia gubernamental."))
    CardBody {
        Heading(w("Forecasts and reminders", "Pronósticos y avisos"))
        Text(w("US National Weather Service (api.weather.gov). US Census ZIP areas use HUD residential centers where verified, otherwise Census points. The label is a town or county. Conditions at your home can differ.",
            "Servicio Meteorológico Nacional de EE. UU. (api.weather.gov). Para las zonas del Censo usamos centros residenciales verificados de HUD u otros puntos del Censo. Se muestra una localidad o un condado. Las condiciones en tu casa pueden variar."))
        Text(w("Check local forecasts and official warnings. These reminders depend on your phone, connection and battery settings. They are not official alerts.",
            "Consulta los pronósticos locales y avisos oficiales. Los recordatorios dependen del teléfono, de la conexión y de la batería. No son alertas oficiales."))
    }
    CardBody {
        Heading(w("Your privacy", "Tu privacidad"))
        Text(w("Your ZIP codes, notes and checklists stay on this phone. No GPS, ads, accounts or tracking. Remove a ZIP under Forecast to erase its data.",
            "Los códigos postales, las notas y las listas se guardan en este teléfono. Sin GPS, anuncios, cuentas ni rastreo. Elimina una zona en Pronóstico para borrar sus datos."))
        Text(w("Your phone sends an approximate point for each ZIP code to api.weather.gov for forecasts, including in the background when reminders are on. Near the coast, it may also check nearby land.",
            "El teléfono envía un punto aproximado de cada zona a api.weather.gov para consultar el pronóstico, incluso en segundo plano si activas avisos. Cerca de la costa también puede consultar puntos en tierra."))
        Text(w("Opening repair help sends the selected ZIP, if any, to our website in your browser. We never receive your notes.",
            "Si abres la ayuda de reparación, el navegador envía a nuestro sitio el código postal seleccionado, si lo hay. Nunca recibimos tus notas."))
        OutlinedButton(onClick = {
            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://waterdamagerepair.now/legal/privacy"))) }
            catch (_: ActivityNotFoundException) { noBrowser = true }
        }) { Text(w("Privacy policy", "Política de privacidad")) }
        if (noBrowser) Text(w("No web browser found.", "No se encontró un navegador."))
        Detail("waterdamagerepair.now/legal/privacy")
    }
}
