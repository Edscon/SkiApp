package com.skiapp.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsRailway
import androidx.compose.material.icons.filled.DownhillSkiing
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.HotTub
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
import com.skiapp.data.StationDef

/** Traduce los ids del contenido (de todas las estaciones) a textos de strings.xml e iconos. */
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
        "ave" -> R.string.gen_ave
        "internacional" -> R.string.gen_internacional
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
        "ave" -> R.string.gen_ave_desc
        "internacional" -> R.string.gen_internacional_desc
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
        "ave" -> Icons.Filled.DirectionsRailway
        "internacional" -> Icons.Filled.FlightTakeoff
        else -> Icons.Filled.Flight
    }

    @StringRes
    fun service(id: String): Int = when (id) {
        "cafeteria" -> R.string.svc_cafeteria
        "alquiler" -> R.string.svc_alquiler
        "escuela" -> R.string.svc_escuela
        "tienda" -> R.string.svc_tienda
        "restaurante" -> R.string.svc_restaurante
        "balneario" -> R.string.svc_balneario
        "helisqui" -> R.string.svc_helisqui
        else -> R.string.svc_apres
    }

    @StringRes
    fun serviceDesc(id: String): Int = when (id) {
        "cafeteria" -> R.string.svc_cafeteria_desc
        "alquiler" -> R.string.svc_alquiler_desc
        "escuela" -> R.string.svc_escuela_desc
        "tienda" -> R.string.svc_tienda_desc
        "restaurante" -> R.string.svc_restaurante_desc
        "balneario" -> R.string.svc_balneario_desc
        "helisqui" -> R.string.svc_helisqui_desc
        else -> R.string.svc_apres_desc
    }

    fun serviceIcon(id: String): ImageVector = when (id) {
        "cafeteria" -> Icons.Filled.LocalCafe
        "alquiler" -> Icons.Filled.DownhillSkiing
        "escuela" -> Icons.Filled.School
        "tienda" -> Icons.Filled.Storefront
        "restaurante" -> Icons.Filled.Restaurant
        "balneario" -> Icons.Filled.HotTub
        "helisqui" -> SkiIcons.Helicopter
        else -> Icons.Filled.Nightlife
    }

    @StringRes
    fun lift(id: String): Int = when (id) {
        "debutantes" -> R.string.lift_debutantes
        "prado" -> R.string.lift_prado
        "collado" -> R.string.lift_collado
        "bosque" -> R.string.lift_bosque
        "cumbre" -> R.string.lift_cumbre
        "valle" -> R.string.lift_valle
        "solana" -> R.string.lift_solana
        "abedul" -> R.string.lift_abedul
        "ibon" -> R.string.lift_ibon
        "laguna" -> R.string.lift_laguna
        "morrena" -> R.string.lift_morrena
        "seracs" -> R.string.lift_seracs
        "hielo" -> R.string.lift_hielo
        "pico_norte" -> R.string.lift_pico_norte
        "teleferico" -> R.string.lift_teleferico
        else -> R.string.lift_glaciar
    }

    /** Nombre de un tipo de remonte por su id. */
    @StringRes
    fun liftType(id: String): Int = when (id) {
        "cinta" -> R.string.lift_type_cinta
        "telesqui" -> R.string.lift_type_telesqui
        "telesilla2" -> R.string.lift_type_telesilla2
        "telesilla4" -> R.string.lift_type_telesilla4
        "telesilla6" -> R.string.lift_type_telesilla6
        "teleferico" -> R.string.lift_type_teleferico
        else -> R.string.lift_type_telecabina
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
        "corzo" -> R.string.slope_corzo
        "liebre" -> R.string.slope_liebre
        "solana" -> R.string.slope_solana
        "arroyo" -> R.string.slope_arroyo
        "abedul" -> R.string.slope_abedul
        "ibon" -> R.string.slope_ibon
        "nutria" -> R.string.slope_nutria
        "laguna" -> R.string.slope_laguna
        "garza" -> R.string.slope_garza
        "parque" -> R.string.slope_parque
        "morrena" -> R.string.slope_morrena
        "grieta" -> R.string.slope_grieta
        "seracs" -> R.string.slope_seracs
        "hielo" -> R.string.slope_hielo
        "cornisa" -> R.string.slope_cornisa
        "norte" -> R.string.slope_norte
        "corredor" -> R.string.slope_corredor
        "vertigo" -> R.string.slope_vertigo
        "helada" -> R.string.slope_helada
        "gran_bajada" -> R.string.slope_gran_bajada
        else -> R.string.slope_diablo
    }

    @StringRes
    fun difficulty(d: Difficulty): Int = when (d) {
        Difficulty.GREEN -> R.string.difficulty_green
        Difficulty.BLUE -> R.string.difficulty_blue
        Difficulty.RED -> R.string.difficulty_red
        Difficulty.BLACK -> R.string.difficulty_black
        Difficulty.PARK -> R.string.difficulty_park
    }

    @StringRes
    fun station(id: Int): Int = if (id <= 1) R.string.station_1 else R.string.station_2

    /** Nombre de una zona de una estación. */
    @StringRes
    fun zone(st: StationDef, zone: Int): Int = if (st.id <= 1) {
        when (zone) {
            1 -> R.string.zone_1
            2 -> R.string.zone_2
            else -> R.string.zone_3
        }
    } else {
        when (zone) {
            1 -> R.string.zone_great_1
            2 -> R.string.zone_great_2
            3 -> R.string.zone_great_3
            else -> R.string.zone_great_4
        }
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
        "freestyle" -> R.string.upg_freestyle
        "forfait_lagos" -> R.string.upg_forfait_lagos
        "rampas" -> R.string.upg_rampas
        "app_gran" -> R.string.upg_app_gran
        "cabinas_xl" -> R.string.upg_cabinas_xl
        "ave_express" -> R.string.upg_ave_express
        "pisapistas_gps" -> R.string.upg_pisapistas_gps
        "hub" -> R.string.upg_hub
        "forfait_glaciar" -> R.string.upg_forfait_glaciar
        "colas_vip" -> R.string.upg_colas_vip
        "termas" -> R.string.upg_termas
        "heli_doble" -> R.string.upg_heli_doble
        "campeonato" -> R.string.upg_campeonato
        "innivacion" -> R.string.upg_innivacion
        "forfait_picos" -> R.string.upg_forfait_picos
        else -> R.string.upg_dj
    }

    @StringRes
    fun perk(id: String): Int = when (id) {
        "capital" -> R.string.perk_capital
        "plantilla" -> R.string.perk_plantilla
        "telesilla" -> R.string.perk_telesilla
        "vigilantes" -> R.string.perk_vigilantes
        "nevadas" -> R.string.perk_nevadas
        "ofertas" -> R.string.perk_ofertas
        "prensa" -> R.string.perk_prensa
        else -> R.string.perk_zona2
    }

    fun perkIcon(id: String): ImageVector = when (id) {
        "capital" -> Icons.Filled.Payments
        "plantilla" -> Icons.Filled.Person
        "telesilla" -> SkiIcons.Lift
        "vigilantes" -> Icons.Filled.NightsStay
        "nevadas" -> Icons.Filled.Cloud
        "ofertas" -> Icons.Filled.Sell
        "prensa" -> Icons.Filled.Newspaper
        else -> Icons.Filled.Landscape
    }

    val upgradeIcon: ImageVector get() = Icons.Filled.AutoAwesome
    val zoneIcon: ImageVector get() = Icons.Filled.AcUnit

    /** Nombre y descripción de cada logro de [com.skiapp.data.Balance.achievements]. */
    fun achievement(id: String): Pair<Int, Int> = when (id) {
        "taquillero" -> R.string.ach_taquillero to R.string.ach_taquillero_desc
        "servicio" -> R.string.ach_servicio to R.string.ach_servicio_desc
        "telesilla" -> R.string.ach_telesilla to R.string.ach_telesilla_desc
        "mejora" -> R.string.ach_mejora to R.string.ach_mejora_desc
        "estrellas" -> R.string.ach_estrellas to R.string.ach_estrellas_desc
        "forfaits" -> R.string.ach_forfaits to R.string.ach_forfaits_desc
        "zona_media" -> R.string.ach_zona_media to R.string.ach_zona_media_desc
        "esq_1k" -> R.string.ach_esq_1k to R.string.ach_esq_1k_desc
        "euros_1k" -> R.string.ach_euros_1k to R.string.ach_euros_1k_desc
        "euros_1m" -> R.string.ach_euros_1m to R.string.ach_euros_1m_desc
        "esq_100k" -> R.string.ach_esq_100k to R.string.ach_esq_100k_desc
        "telecabina" -> R.string.ach_telecabina to R.string.ach_telecabina_desc
        "mejoras_15" -> R.string.ach_mejoras_15 to R.string.ach_mejoras_15_desc
        "cumbre" -> R.string.ach_cumbre to R.string.ach_cumbre_desc
        "colores" -> R.string.ach_colores to R.string.ach_colores_desc
        "servicios" -> R.string.ach_servicios to R.string.ach_servicios_desc
        "euros_1b" -> R.string.ach_euros_1b to R.string.ach_euros_1b_desc
        "temporada" -> R.string.ach_temporada to R.string.ach_temporada_desc
        "ventaja" -> R.string.ach_ventaja to R.string.ach_ventaja_desc
        "gran_estacion" -> R.string.ach_gran_estacion to R.string.ach_gran_estacion_desc
        "snowpark" -> R.string.ach_snowpark to R.string.ach_snowpark_desc
        "cristales_100" -> R.string.ach_cristales_100 to R.string.ach_cristales_100_desc
        "glaciar" -> R.string.ach_glaciar to R.string.ach_glaciar_desc
        "teleferico" -> R.string.ach_teleferico to R.string.ach_teleferico_desc
        "picos" -> R.string.ach_picos to R.string.ach_picos_desc
        "helisqui" -> R.string.ach_helisqui to R.string.ach_helisqui_desc
        "euros_1t" -> R.string.ach_euros_1t to R.string.ach_euros_1t_desc
        "cristales_300" -> R.string.ach_cristales_300 to R.string.ach_cristales_300_desc
        "temporadas_10" -> R.string.ach_temporadas_10 to R.string.ach_temporadas_10_desc
        "tienda" -> R.string.ach_tienda to R.string.ach_tienda_desc
        else -> error("Logro sin textos: $id")
    }
}
