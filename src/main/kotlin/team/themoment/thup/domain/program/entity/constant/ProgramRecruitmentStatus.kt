package team.themoment.thup.domain.program.entity.constant

/**
 * 학생에게 보여 주는 모집 상태. 저장된 ProgramStatus와 현재 시각으로 정한다.
 */
enum class ProgramRecruitmentStatus {
    OPEN, // 모집중
    CLOSED, // 마감: 신청 마감이 지났거나 관리자가 마감
    ENDED, // 종료: 프로그램이 시작했거나 관리자가 종료
}
