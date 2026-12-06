package fr.pepsfood.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import java.text.Normalizer
import java.util.Locale

private val accents = Regex("\\p{M}+")

private fun artFor(name: String, rules: List<Pair<Regex, Int>>): Int? {
    val normalized =
        Normalizer.normalize(name.lowercase(Locale.ROOT).replace("œ", "oe"), Normalizer.Form.NFD)
            .replace(accents, "")
    return rules.firstOrNull { it.first.containsMatchIn(normalized) }?.second
}

private val products =
    listOf(
        Regex("""\b(?:pomme de terre|pommes de terre|patate)s?\b""") to R.drawable.food_art_potato,
        Regex("""\b(?:tomate)s?\b""") to R.drawable.food_art_tomato,
        Regex("""\b(?:carotte)s?\b""") to R.drawable.food_art_carrot,
        Regex("""\b(?:courgette)s?\b""") to R.drawable.food_art_zucchini,
        Regex("""\b(?:pomme)s?\b""") to R.drawable.food_art_apple,
        Regex("""\b(?:oeuf)s?\b""") to R.drawable.food_art_egg,
        Regex("""\b(?:lait)s?\b""") to R.drawable.food_art_milk,
        Regex("""\b(?:fromage|emmental|comte|parmesan)s?\b""") to R.drawable.food_art_cheese,
        Regex("""\b(?:pain|baguette)s?\b""") to R.drawable.food_art_bread,
        Regex("""\b(?:pates|spaghetti|tagliatelle|penne|coquillettes)s?\b""") to
            R.drawable.food_art_noodles,
        Regex("""\b(?:riz)s?\b""") to R.drawable.food_art_rice,
        Regex("""\b(?:poisson|saumon|thon|cabillaud|sardine|truite)s?\b""") to
            R.drawable.food_art_fish,
        Regex("""\b(?:oignon)s?\b""") to R.drawable.food_art_onion,
        Regex("""\b(?:banane)s?\b""") to R.drawable.food_art_banana,
        Regex("""\b(?:citron)s?\b""") to R.drawable.food_art_lemon,
        Regex("""\b(?:fraise)s?\b""") to R.drawable.food_art_berry,
        Regex("""\b(?:brocoli)s?\b""") to R.drawable.food_art_broccoli,
        Regex("""\b(?:ail)s?\b""") to R.drawable.food_art_garlic,
        Regex("""\b(?:farine)s?\b""") to R.drawable.food_art_flour,
        Regex("""\b(?:huile)s?\b""") to R.drawable.food_art_oil,
        Regex("""\b(?:poulet)s?\b""") to R.drawable.food_art_chicken,
        Regex("""\b(?:jus)s?\b""") to R.drawable.food_art_juice,
    )
private val recipes =
    listOf(
        Regex("""\b(?:soupe|potage|veloute|bouillon|minestrone|gaspacho)s?\b""") to
            R.drawable.food_art_soup,
        Regex("""\b(?:salade|salades|crudites)s?\b""") to R.drawable.food_art_salad,
        Regex("""\b(?:tarte|tartes|tartelette|quiche)s?\b""") to R.drawable.food_art_tart,
        Regex(
            """\b(?:pates|spaghetti|tagliatelle|lasagne|linguine|penne|macaroni|ravioli)s?\b"""
        ) to R.drawable.food_art_pasta,
        Regex(
            """\b(?:gateau|gateaux|brownie|cake|fondant|moelleux|buche|desserts|patisseries)s?\b"""
        ) to R.drawable.food_art_cake,
        Regex("""\b(?:pain|baguette|brioche|pains)s?\b""") to R.drawable.food_art_loaf,
        Regex("""\b(?:cocktail|boisson|limonade|smoothie|cocktails|boissons)s?\b""") to
            R.drawable.food_art_juice,
    )

internal fun productArt(name: String) = artFor(name, products) ?: R.drawable.food_art_basket

internal fun recipeArt(name: String, categories: String = "") =
    artFor(name, recipes) ?: artFor(categories, recipes) ?: R.drawable.food_art_pot

@Composable
internal fun FoodArt(image: Int, modifier: Modifier) {
    Image(
        painterResource(image),
        contentDescription = null,
        modifier = modifier.clip(RoundedCornerShape(10.dp)),
    )
}
