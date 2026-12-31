package team.themoment.thup.domain.externaljob.entity.constant

enum class CollectionStatus {
    RUNNING, // 수집 중
    SUCCESS, // 끝까지 수집함. 개별 공고의 실패는 failedCount로 확인한다
    FAILED, // 플랫폼 호출 실패 등으로 중단됨. 중단 전까지 저장한 공고는 남는다
}
