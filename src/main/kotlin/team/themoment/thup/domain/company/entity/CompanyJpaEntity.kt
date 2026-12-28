package team.themoment.thup.domain.company.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.hibernate.annotations.CreationTimestamp
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.entity.constant.MouStatus
import java.time.LocalDate
import java.time.LocalDateTime

@Entity
@Table(
    name = "tb_company",
    uniqueConstraints = [UniqueConstraint(columnNames = ["name"])],
)
class CompanyJpaEntity(
    @Column(name = "name", nullable = false, length = 100)
    var name: String,
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, columnDefinition = "VARCHAR(30) NOT NULL")
    var type: CompanyType,
    @Column(name = "introduction", length = 2000)
    var introduction: String? = null,
    @Column(name = "homepage_url", length = 500)
    var homepageUrl: String? = null,
    // MOU 협약 기간. MOU 기업이 아니면 둘 다 null이다. 필수가 되기 전에 등록한 MOU 기업도 null일 수 있다
    @Column(name = "mou_start")
    var mouStart: LocalDate? = null,
    @Column(name = "mou_end")
    var mouEnd: LocalDate? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime? = null
        protected set

    // 로고는 정보 수정과 별개로 파일 업로드로만 바꾼다
    @Column(name = "logo_key", length = 255)
    var logoKey: String? = null
        protected set

    @Column(name = "logo_content_type", length = 50)
    var logoContentType: String? = null
        protected set

    fun changeLogo(
        logoKey: String,
        logoContentType: String,
    ) {
        this.logoKey = logoKey
        this.logoContentType = logoContentType
    }

    fun removeLogo() {
        logoKey = null
        logoContentType = null
    }

    fun update(
        name: String,
        type: CompanyType,
        introduction: String?,
        homepageUrl: String?,
        mouStart: LocalDate?,
        mouEnd: LocalDate?,
    ) {
        this.name = name
        this.type = type
        this.introduction = introduction
        this.homepageUrl = homepageUrl
        this.mouStart = mouStart
        this.mouEnd = mouEnd
    }

    /** 만료일이 없으면(MOU 기업이 아니거나 협약 기간을 입력하지 않은 기업) null을 반환한다. */
    fun mouStatusAt(today: LocalDate): MouStatus? {
        val end = mouEnd ?: return null
        return when {
            end.isBefore(today) -> MouStatus.EXPIRED
            end.isAfter(today.plusDays(MOU_EXPIRING_SOON_DAYS)) -> MouStatus.ACTIVE
            else -> MouStatus.EXPIRING_SOON
        }
    }

    companion object {
        // 만료 전에 기업 협의와 학교 결재를 거쳐 갱신을 마칠 수 있도록 두 달 전부터 표시한다
        private const val MOU_EXPIRING_SOON_DAYS = 60L
    }
}
