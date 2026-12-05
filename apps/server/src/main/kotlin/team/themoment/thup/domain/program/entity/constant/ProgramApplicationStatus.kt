package team.themoment.thup.domain.program.entity.constant

enum class ProgramApplicationStatus {
    PENDING, // 검토 대기
    CONFIRMED, // 선발 확정 (정원에 반영됨)
    REJECTED, // 미선발
}
