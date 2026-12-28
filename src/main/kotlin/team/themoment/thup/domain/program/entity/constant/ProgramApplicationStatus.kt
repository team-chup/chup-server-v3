package team.themoment.thup.domain.program.entity.constant

enum class ProgramApplicationStatus {
    PENDING, // 검토 대기 (신청 완료, 선발 전)
    WAITLISTED, // 정원 마감 후 대기 신청 (취소자가 생기면 신청 순으로 자동 확정)
    CONFIRMED, // 선발 확정 (정원에 반영됨)
    REJECTED, // 미선발
    CANCELLED, // 학생이 신청 마감 전에 취소 (기록으로 보존)
}
