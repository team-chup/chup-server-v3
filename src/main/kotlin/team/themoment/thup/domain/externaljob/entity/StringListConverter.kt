package team.themoment.thup.domain.externaljob.entity

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

/** 쉼표로 이어 한 컬럼에 저장한다. 쉼표가 든 값은 저장하기 전에 입력 검증에서 막는다. */
@Converter
class StringListConverter : AttributeConverter<List<String>, String> {
    override fun convertToDatabaseColumn(attribute: List<String>?): String = attribute.orEmpty().joinToString(",")

    override fun convertToEntityAttribute(dbData: String?): List<String> = dbData.orEmpty().split(',').filter { it.isNotBlank() }
}
