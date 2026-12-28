package team.themoment.thup.domain.company.entity.constant

enum class MouStatus {
    ACTIVE, // 만료일까지 여유가 있음
    EXPIRING_SOON, // 만료 임박. 만료일 당일까지 포함한다
    EXPIRED, // 만료일이 지남
}
