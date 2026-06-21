@file:OptIn(InternalResourceApi::class)

package basicai.shared.generated.resources

import kotlin.OptIn
import kotlin.String
import kotlin.collections.MutableMap
import org.jetbrains.compose.resources.FontResource
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.ResourceContentHash
import org.jetbrains.compose.resources.ResourceItem

private const val MD: String = "composeResources/basicai.shared.generated.resources/"

@delegate:ResourceContentHash(-1_848_245_903)
internal val Res.font.EBGaramond_Italic_VariableFont_wght: FontResource by lazy {
      FontResource("font:EBGaramond_Italic_VariableFont_wght", setOf(
        ResourceItem(setOf(), "${MD}font/EBGaramond-Italic-VariableFont_wght.ttf", -1, -1),
      ))
    }

@delegate:ResourceContentHash(1_191_252_651)
internal val Res.font.EBGaramond_VariableFont_wght: FontResource by lazy {
      FontResource("font:EBGaramond_VariableFont_wght", setOf(
        ResourceItem(setOf(), "${MD}font/EBGaramond-VariableFont_wght.ttf", -1, -1),
      ))
    }

@InternalResourceApi
internal fun _collectCommonMainFont0Resources(map: MutableMap<String, FontResource>) {
  map.put("EBGaramond_Italic_VariableFont_wght", Res.font.EBGaramond_Italic_VariableFont_wght)
  map.put("EBGaramond_VariableFont_wght", Res.font.EBGaramond_VariableFont_wght)
}
