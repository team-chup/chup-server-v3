package team.themoment.thup.domain.program.entity.constant

enum class ProgramSelectionType {
    FIRST_COME, // 선착순: 신청 즉시 확정되고 정원에 반영된다
    REVIEW, // 검토 후 선발: 대기 상태로 두었다가 관리자가 확정할 때 정원에 반영된다
}
