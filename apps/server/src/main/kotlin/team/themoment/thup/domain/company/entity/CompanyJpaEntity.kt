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

    fun update(
        name: String,
        type: CompanyType,
        introduction: String?,
        homepageUrl: String?,
    ) {
        this.name = name
        this.type = type
        this.introduction = introduction
        this.homepageUrl = homepageUrl
    }
}
