package app.daily.notebook.core

import java.util.Locale

data class Category(val id: String, val name: String)

const val OTHER = "other"
val CATEGORIES = listOf(Category("food", "Food"), Category("groceries", "Groceries"), Category("transport", "Transport"), Category("home", "Home"),
    Category("phone", "Phone"), Category("clothes", "Clothes"), Category("health", "Health"), Category(OTHER, "Other"))

/** The same word from different keyboards: letter case, Arabic and Kurdish forms of a letter, invisible signs. */
fun key(word: String) = word.trim().lowercase(Locale.ROOT).replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace(Regex("[\u200B-\u200F\u0640\u064B-\u0652]"), "")

/** What the app knows by itself, in English and Sorani. What the person corrects comes before this (Book.words). */
internal val KNOWN: Map<String, String> = mapOf(
    "food" to """lunch, dinner, breakfast, food, restaurant, coffee, cafe, tea, pizza, burger, kebab, kabab, sandwich, shawarma, falafel, snack, juice, sweets, ice cream, icecream, cake, meal, wrap
        نانی نیوەڕۆ, نانی ئێوارە, نانی بەیانی, نیوەڕۆ, شێو, قاوەڵتی, خواردن, چێشتخانە, ڕێستۆرانت, ڕێستورانت, قاوە, چا, چای, چایی, پیتزا, کەباب, شاورمە, لەفە, فەلافل, ئایسکرێم, شیرینی, کێک, شەربەت""",
    "groceries" to """groceries, grocery, bread, milk, egg, fruit, vegetable, meat, chicken, rice, market, supermarket, bazaar, bazar, cheese, yogurt, water, sugar, oil
        نان, سەموون, بازاڕ, مارکێت, سوپەرمارکێت, میوە, سەوزە, گۆشت, مریشک, شیر, هێلکە, برنج, ماست, پەنیر, ئاو, شەکر, ڕۆن""",
    "transport" to """taxi, bus, fuel, petrol, gasoline, benzin, parking, car, car wash, ticket, train, flight, tyre, tire
        تاکسی, پاس, بەنزین, سووتەمەنی, پارکینگ, سەیارە, ئۆتۆمبێل, کرێی تاکسی, تەکسی""",
    "home" to """rent, electricity, generator, gas, furniture, cleaning, internet, wifi, repair
        کرێ, کرێی خانوو, خانوو, کارەبا, مۆلیدە, غاز, ئینتەرنێت, کەلوپەل""",
    "phone" to "phone, sim, recharge, balance, mobile\nمۆبایل, بالانس, سیم, کارتی مۆبایل",
    "clothes" to "clothes, shoe, shirt, tshirt, t-shirt, jacket, trousers, jeans, dress, socks\nجل, جلوبەرگ, پێڵاو, کراس, پانتۆڵ, چاکەت",
    "health" to "doctor, medicine, pharmacy, dentist, hospital, glasses\nدکتۆر, پزیشک, دەرمان, دەرمانخانە, نەخۆشخانە, ددان",
).flatMap { (category, words) -> words.split(',', '\n').map { key(it) to category } }.toMap()

/** The whole text first, then word by word; what was learned goes before what is known. */
fun Book.guess(word: String): String {
    val all = key(word); val parts = all.split(' ').filter { it.isNotEmpty() }
    fun known(w: String) = KNOWN[w] ?: KNOWN[w.removeSuffix("s")]
    val c = words[all] ?: known(all) ?: parts.firstNotNullOfOrNull { words[it] } ?: parts.firstNotNullOfOrNull { known(it) }
    return c?.takeIf { id -> categories.any { it.id == id } } ?: OTHER
}
