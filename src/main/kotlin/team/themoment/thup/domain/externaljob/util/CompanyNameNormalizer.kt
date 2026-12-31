package team.themoment.thup.domain.externaljob.util

/**
 * 플랫폼마다 다르게 적는 법인 표기와 공백을 지워 등록된 기업과 비교한다.
 * 예: "(주)더모먼트", "주식회사 더모먼트", "더모먼트"는 같은 기업으로 본다.
 */
object CompanyNameNormalizer {
    private val CORPORATE_MARKS = Regex("\\(주\\)|㈜|주식회사|\\(유\\)|유한회사|\\s+")

    fun normalize(name: String): String = name.replace(CORPORATE_MARKS, "").lowercase()
}
