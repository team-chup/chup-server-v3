package team.themoment.thup.domain.program.entity.constant

enum class ProgramStatus {
    OPEN, // 운영 중
    CANCELLED, // 신청자가 있는 상태에서 삭제 요청된 프로그램. 신청 내역 보존을 위해 행을 남긴다
}
