package com.leo.tiebaread.core.model

/**
 * 应用的品牌信息集中在这里。
 *
 * 改名字、换仓库地址、换作者只需要改这一个文件；
 * 关于页、设置页、分享文案、导出文件名都从这里取值。
 */
object AppBrand {
    /** 桌面上显示的应用名。 */
    const val displayName: String = "贴吧轻读"

    /** 英文名，用于文件名前缀等不适合放中文的场合。 */
    const val latinName: String = "TiebaRead"

    /** 作者显示名。 */
    const val authorName: String = "leisihao"

    /** 作者主页。 */
    const val authorUrl: String = "https://github.com/2314254971"

    /** 本项目源码地址；留空时关于页隐藏「查看源代码」。 */
    const val projectUrl: String = ""

    /** 上游项目：GPL-3.0 要求保留出处。 */
    const val upstreamName: String = "TiebaPure-Android"
    const val upstreamUrl: String = "https://github.com/infinityf4p/TiebaPure-Android"

    const val licenseName: String = "GPL-3.0-only"
    const val licenseUrl: String = "https://www.gnu.org/licenses/gpl-3.0.html"
}
