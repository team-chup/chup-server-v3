package team.themoment.thup.domain.program.entity

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter
class ProgramTargetGradesConverter : AttributeConverter<List<Int>, String> {
    override fun convertToDatabaseColumn(attribute: List<Int>?): String? = attribute?.joinToString(",")

    // NULL은 전체 학년을 허용하고, 읽을 수 없는 값만 남은 경우에는 어느 학년도 허용하지 않는다.
    override fun convertToEntityAttribute(dbData: String?): List<Int>? =
        dbData
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull()?.takeIf { grade -> grade in 1..3 } }
            ?.distinct()
}
