package com.phoneuse.organism

/** Conservative, explicit call imperatives in Korean and Chinese (simplified/traditional).
 * The role must exist in the role catalogue. No free-form guessing or negated commands.
 */
object EastAsianCall {
    val aliases = mapOf(
        "mom" to listOf("妈妈","媽媽","母亲","母親","妈","媽"),
        "dad" to listOf("爸爸","父亲","父親","爸"),
        "brother" to listOf("兄弟"),
        "sister" to listOf("姐妹","姊妹"),
        "daughter" to listOf("女儿","女兒"),
        "son" to listOf("儿子","兒子"),
        "grandma" to listOf("祖母","할머니"),
        "grandpa" to listOf("祖父","할아버지"),
        "wife" to listOf("老婆","妻子","太太","와이프"),
        "husband" to listOf("老公","丈夫","先生"),
        "partner" to listOf("伴侣","伴侶","对象","對象","애인","연인"),
        "uncle" to listOf("叔叔","삼촌"),
        "aunt" to listOf("阿姨","이모"),
        "cousin" to listOf("表亲","表親","堂亲","堂親"),
        "friend" to listOf("朋友","好友")
    )
    val specific = listOf(
        ContactRoles.Role("older_brother","Older brother",listOf("older brother","哥哥","형","오빠")),
        ContactRoles.Role("younger_brother","Younger brother",listOf("younger brother","弟弟","남동생")),
        ContactRoles.Role("older_sister","Older sister",listOf("older sister","姐姐","姊姊","언니","누나")),
        ContactRoles.Role("younger_sister","Younger sister",listOf("younger sister","妹妹","여동생")),
        ContactRoles.Role("maternal_grandma","Maternal grandmother",listOf("maternal grandmother","外婆","外祖母","姥姥","외할머니")),
        ContactRoles.Role("maternal_grandpa","Maternal grandfather",listOf("maternal grandfather","外公","外祖父","姥爷","姥爺","외할아버지")),
        ContactRoles.Role("paternal_grandma","Paternal grandmother",listOf("paternal grandmother","奶奶","친할머니")),
        ContactRoles.Role("paternal_grandpa","Paternal grandfather",listOf("paternal grandfather","爷爷","爺爺","친할아버지"))
    )
    private val korean = Regex("""^(?:제\s*|우리\s*|내\s*)?(.{1,40}?)(?:에게|한테|께)\s*전화\s*(?:해\s*줘|해\s*주세요|해|해요|걸어\s*줘|걸어\s*주세요|걸어|걸어요|하세요)[.!?。！？]?$""")
    private val chinese = listOf(
        Regex("""^(?:请|請)?(?:帮我|幫我)?(?:给|給)(?:我(?:的)?)?(.{1,40}?)打电话[。！？.!?]?$"""),
        Regex("""^(?:请|請)?(?:帮我|幫我)?(?:给|給)(?:我(?:的)?)?(.{1,40}?)打電話[。！？.!?]?$"""),
        Regex("""^(?:请|請)?(?:帮我|幫我)?(?:打电话给|打電話給|打给|打給)(?:我(?:的)?)?(.{1,40}?)[。！？.!?]?$""")
    )
    fun recipient(text:String):String? {
        val clean=text.trim()
        val role=(korean.matchEntire(clean) ?: chinese.firstNotNullOfOrNull{it.matchEntire(clean)})?.groupValues?.get(1) ?: return null
        return ContactRoles.key(role.trim())
    }
}
