package app.kompas.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import app.kompas.R
import app.kompas.data.db.BuiltInTags
import app.kompas.domain.model.SymptomTag

/** Design order, matching [BuiltInTags.rows]. */
internal val builtInTagNameRes: List<Int> = listOf(
    R.string.tag_headache,
    R.string.tag_fever,
    R.string.tag_cough,
    R.string.tag_sore_throat,
    R.string.tag_nausea,
    R.string.tag_stomach_ache,
    R.string.tag_tiredness,
    R.string.tag_runny_nose,
)

@Composable
fun SymptomTag.displayLabel(): String {
    val index = BuiltInTags.rows.indexOfFirst { it.first == id }
    if (index in builtInTagNameRes.indices) return stringResource(builtInTagNameRes[index])
    val locales = LocalConfiguration.current.locales
    val polish = !locales.isEmpty && locales[0].language == "pl"
    return if (polish) labelPl else labelEn
}
