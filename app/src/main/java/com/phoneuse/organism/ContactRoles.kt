package com.phoneuse.organism

import java.util.Locale

/** Explicit roles and user-defined names. Roles never imply that a person exists. */
object ContactRoles {
    data class Role(val key:String,val label:String,val aliases:List<String>)
    val defaults = listOf(
        Role("mom","Mom / Mother",listOf("mom","mum","mother","mama","mommy","mummy","omoni","omma","eomma","eomeoni","omaga","umma","umoni","\u043c\u0430\u043c\u0430","\u043c\u0430\u043c\u0435","\u043c\u0430\u0442\u044c","\uc5c4\ub9c8","\uc5b4\uba38\ub2c8","\uc5c4\uba38\ub2c8")),
        Role("dad","Dad / Father",listOf("dad","father","papa","daddy","\u043f\u0430\u043f\u0430","\u043f\u0430\u043f\u0435","\u043e\u0442\u0435\u0446","\u043e\u0442\u0446\u0443","\uc544\ube60","\uc544\ubc84\uc9c0")),
        Role("brother","Brother",listOf("brother","bro","\u0431\u0440\u0430\u0442","\u0431\u0440\u0430\u0442\u0443","\ud615","\uc624\ube60","\ub0a8\ub3d9\uc0dd")),
        Role("sister","Sister",listOf("sister","sis","\u0441\u0435\u0441\u0442\u0440\u0430","\u0441\u0435\u0441\u0442\u0440\u0435","\u0441\u0451\u0441\u0442\u0440\u0430","\uc5b8\ub2c8","\ub204\ub098","\uc5ec\ub3d9\uc0dd")),
        Role("daughter","Daughter",listOf("daughter","\u0434\u043e\u0447\u044c","\u0434\u043e\u0447\u0435\u0440\u0438","\ub538")),
        Role("son","Son",listOf("son","\u0441\u044b\u043d","\u0441\u044b\u043d\u0443","\uc544\ub4e4")),
        Role("grandma","Grandma / Grandmother",listOf("grandma","grandmother","granny","nan","\u0431\u0430\u0431\u0443\u0448\u043a\u0430","\u0431\u0430\u0431\u0443\u0448\u043a\u0435","\ud560\uba38\ub2c8")),
        Role("grandpa","Grandpa / Grandfather",listOf("grandpa","grandfather","granddad","\u0434\u0435\u0434\u0443\u0448\u043a\u0430","\u0434\u0435\u0434\u0443\u0448\u043a\u0435","\u0434\u0435\u0434","\ud560\uc544\ubc84\uc9c0")),
        Role("wife","Wife",listOf("wife","\u0436\u0435\u043d\u0430","\u0436\u0435\u043d\u0435","\uc544\ub0b4")),
        Role("husband","Husband",listOf("husband","\u043c\u0443\u0436","\u043c\u0443\u0436\u0443","\ub0a8\ud3b8")),
        Role("partner","Partner",listOf("partner","\u043f\u0430\u0440\u0442\u043d\u0435\u0440","\u043f\u0430\u0440\u0442\u043d\u0451\u0440","\u043f\u0430\u0440\u0442\u043d\u0435\u0440\u0443","\u043f\u0430\u0440\u0442\u043d\u0451\u0440\u0443")),
        Role("uncle","Uncle",listOf("uncle","\u0434\u044f\u0434\u044f","\u0434\u044f\u0434\u0435","\uc0bc\ucd0c")),
        Role("aunt","Aunt",listOf("aunt","auntie","\u0442\u0451\u0442\u044f","\u0442\u0435\u0442\u044f","\u0442\u0451\u0442\u0435","\u0442\u0435\u0442\u0435","\uc774\ubaa8")),
        Role("cousin","Cousin",listOf("cousin","\u043a\u0443\u0437\u0435\u043d","\u043a\u0443\u0437\u0438\u043d","\uc0ac\ucd0c")),
        Role("friend","Friend",listOf("friend","\u0434\u0440\u0443\u0433","\u0434\u0440\u0443\u0433\u0443","\uce5c\uad6c"))
    ).map { role ->
        val specificAliases = EastAsianCall.specific.flatMap { it.aliases }.toSet()
        role.copy(aliases = (role.aliases + EastAsianCall.aliases[role.key].orEmpty()).distinct().filterNot { it in specificAliases })
    } + EastAsianCall.specific
    fun normalize(text:String):String = text.trim().lowercase(Locale.ROOT)
        .replace(Regex("\\s+")," ").removePrefix("my ").removePrefix("\u043c\u043e\u0435\u0439 ").removePrefix("\u043c\u043e\u0435\u043c\u0443 ")
    fun key(text:String):String? {
        val n=normalize(text)
        return defaults.firstOrNull{ n==it.key || n in it.aliases }?.key
    }
    fun aliases(text:String):List<String> = defaults.firstOrNull{it.key==key(text)}?.let { (listOf(it.key) + it.aliases).distinct() }.orEmpty()
    /** A display name may contain several translations of the same role, separators or emoji.
     * Do not interpret arbitrary names, "mother-in-law", or mixed family roles as a match.
     */
    fun displayKey(text:String):String? {
        val n = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim()
        key(n)?.let { return it }
        if (n.isBlank()) return null
        val words = n.split(Regex("""\s+"""))
        // Match complete alias phrases, longest first, with the same role throughout.
        val role = defaults.firstOrNull { candidate ->
            val names = (candidate.aliases + candidate.key).map {
                it.replace('_',' ').split(" ").filter(String::isNotBlank)
            }.sortedByDescending { it.size }
            var i = 0
            while (i < words.size) {
                val match = names.firstOrNull { a ->
                    a.isNotEmpty() && i+a.size <= words.size && words.subList(i,i+a.size) == a
                } ?: break
                i += match.size
            }
            i == words.size
        }
        return role?.key
    }
    /** Broader matches are suggestions only, never automatic recipients. */
    fun suggestsRole(text:String, role:String):Boolean {
        if (displayKey(text) == role) return true
        val n = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT).replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim()
        if (n.isBlank()) return false
        val words = " $n "
        return aliases(role).any { alias -> words.contains(" ${alias.replace('_',' ')} ") }
    }
    fun customKey(text:String):String? {
        val n=normalize(text)
        if(n.length !in 2..60 || n.none(Char::isLetter) || n.any{!it.isLetterOrDigit() && it !in " -_'"})return null
        if(key(n)!=null)return null
        return "custom:"+n
    }
    fun valid(key:String):Boolean = defaults.any{it.key==key} ||
        key.startsWith("custom:") && customKey(key.removePrefix("custom:"))==key
}
