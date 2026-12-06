package com.skiapp.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DownhillSkiing
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Nightlife
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Signpost
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Train
import androidx.compose.ui.graphics.vector.ImageVector
import com.skiapp.R
import com.skiapp.data.Difficulty

/** Traduce los ids del contenido a textos de strings.xml e iconos. */
object ContentNames {
    @StringRes
    fun generator(id: String): Int = when (id) {
        "taquillero" -> R.string.gen_taquillero
        "cartel" -> R.string.gen_cartel
        "web" -> R.string.gen_web
        "autobus" -> R.string.gen_autobus
        "agencia" -> R.string.gen_agencia
        "hotel" -> R.string.gen_hotel
        "tren" -> R.string.gen_tren
        else -> R.string.gen_aeropuerto
    }

    @StringRes
    fun generatorDesc(id: String): Int = when (id) {
        "taquillero" -> R.string.gen_taquillero_desc
        "cartel" -> R.string.gen_cartel_desc
        "web" -> R.string.gen_web_desc
        "autobus" -> R.string.gen_autobus_desc
        "agencia" -> R.string.gen_agencia_desc
        "hotel" -> R.string.gen_hotel_desc
        "tren" -> R.string.gen_tren_desc
        else -> R.string.gen_aeropuerto_desc
    }

    fun generatorIcon(id: String): ImageVector = when (id) {
        "taquillero" -> Icons.Filled.Person
        "cartel" -> Icons.Filled.Signpost
        "web" -> Icons.Filled.Language
        "autobus" -> Icons.Filled.DirectionsBus
        "agencia" -> Icons.Filled.Luggage
        "hotel" -> Icons.Filled.Hotel
        "tren" -> Icons.Filled.Train
        else -> Icons.Filled.Flight
    }

    @StringRes
    fun service(id: String): Int = when (id) {
        "cafeteria" -> R.string.svc_cafeteria
        "alquiler" -> R.string.svc_alquiler
        "escuela" -> R.string.svc_escuela
        "tienda" -> R.string.svc_tienda
        "restaurante" -> R.string.svc_restaurante
        else -> R.string.svc_apres
    }

    @StringRes
    fun serviceDesc(id: String): Int = when (id) {
        "cafeteria" -> R.string.svc_cafeteria_desc
        "alquiler" -> R.string.svc_alquiler_desc
        "escuela" -> R.string.svc_escuela_desc
        "tienda" -> R.string.svc_tienda_desc
        "restaurante" -> R.string.svc_restaurante_desc
        else -> R.string.svc_apres_desc
    }

    fun serviceIcon(id: String): ImageVector = when (id) {
        "cafeteria" -> Icons.Filled.LocalCafe
        "alquiler" -> Icons.Filled.DownhillSkiing
        "escuela" -> Icons.Filled.School
        "tienda" -> Icons.Filled.Storefront
        "restaurante" -> Icons.Filled.Restaurant
        else -> Icons.Filled.Nightlife
    }

    @StringRes
    fun lift(id: String): Int = when (id) {
        "debutantes" -> R.string.lift_debutantes
        "prado" -> R.string.lift_prado
        "collado" -> R.string.lift_collado
        "bosque" -> R.string.lift_bosque
        "cumbre" -> R.string.lift_cumbre
        else -> R.string.lift_glaciar
    }

    /** Nombre del tipo de remonte para un índice de tipo (6+ son niveles extra de telecabina). */
    @StringRes
    fun liftType(typeIndex: Int): Int = when (typeIndex) {
        0 -> R.string.lift_type_cinta
        1 -> R.string.lift_type_telesqui
        2 -> R.string.lift_type_telesilla2
        3 -> R.string.lift_type_telesilla4
        4 -> R.string.lift_type_telesilla6
        5 -> R.string.lift_type_telecabina
        else -> R.string.lift_type_extra
    }

    @StringRes
    fun slope(id: String): Int = when (id) {
        "conejo" -> R.string.slope_conejo
        "ardilla" -> R.string.slope_ardilla
        "prado" -> R.string.slope_prado
        "mirador" -> R.string.slope_mirador
        "pinar" -> R.string.slope_pinar
        "collado" -> R.string.slope_collado
        "bosque" -> R.string.slope_bosque
        "rebeco" -> R.string.slope_rebeco
        "cumbre" -> R.string.slope_cumbre
        "aguila" -> R.string.slope_aguila
        "glaciar" -> R.string.slope_glaciar
        else -> R.string.slope_diablo
    }

    @StringRes
    fun difficulty(d: Difficulty): Int = when (d) {
        Difficulty.GREEN -> R.string.difficulty_green
        Difficulty.BLUE -> R.string.difficulty_blue
        Difficulty.RED -> R.string.difficulty_red
        Difficulty.BLACK -> R.string.difficulty_black
    }

    @StringRes
    fun zone(zone: Int): Int = when (zone) {
        1 -> R.string.zone_1
        2 -> R.string.zone_2
        else -> R.string.zone_3
    }

    @StringRes
    fun upgrade(id: String): Int = when (id) {
        "tpv" -> R.string.upg_tpv
        "uniformes" -> R.string.upg_uniformes
        "engrase" -> R.string.upg_engrase
        "pisapistas" -> R.string.upg_pisapistas
        "luminosos" -> R.string.upg_luminosos
        "forfait_digital" -> R.string.upg_forfait_digital
        "menu" -> R.string.upg_menu
        "fidelidad" -> R.string.upg_fidelidad
        "web_idiomas" -> R.string.upg_web_idiomas
        "premium" -> R.string.upg_premium
        "megafonia" -> R.string.upg_megafonia
        "canones" -> R.string.upg_canones
        "vigilancia" -> R.string.upg_vigilancia
        "autobuses_e" -> R.string.upg_autobuses_e
        "torniquetes" -> R.string.upg_torniquetes
        "patrulla" -> R.string.upg_patrulla
        "temporada" -> R.string.upg_temporada
        "monitores" -> R.string.upg_monitores
        "paquetes" -> R.string.upg_paquetes
        "app" -> R.string.upg_app
        "escaparate" -> R.string.upg_escaparate
        "spa" -> R.string.upg_spa
        "marca" -> R.string.upg_marca
        "tren_directo" -> R.string.upg_tren_directo
        "terraza" -> R.string.upg_terraza
        "vuelos" -> R.string.upg_vuelos
        else -> R.string.upg_dj
    }

    @StringRes
    fun perk(id: String): Int = when (id) {
        "capital" -> R.string.perk_capital
        "plantilla" -> R.string.perk_plantilla
        "telesilla" -> R.string.perk_telesilla
        "vigilantes" -> R.string.perk_vigilantes
        "ofertas" -> R.string.perk_ofertas
        "prensa" -> R.string.perk_prensa
        else -> R.string.perk_zona2
    }

    fun perkIcon(id: String): ImageVector = when (id) {
        "capital" -> Icons.Filled.Payments
        "plantilla" -> Icons.Filled.Person
        "telesilla" -> SkiIcons.Lift
        "vigilantes" -> Icons.Filled.NightsStay
        "ofertas" -> Icons.Filled.Sell
        "prensa" -> Icons.Filled.Newspaper
        else -> Icons.Filled.Landscape
    }

    val upgradeIcon: ImageVector get() = Icons.Filled.AutoAwesome
    val zoneIcon: ImageVector get() = Icons.Filled.AcUnit
}
