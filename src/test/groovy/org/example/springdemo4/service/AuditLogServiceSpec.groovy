package org.example.springdemo4.service

import org.example.springdemo4.dto.response.AuditLogResponse
import org.example.springdemo4.entity.AuditLogEntity
import org.example.springdemo4.mapper.AuditLogMapper
import org.example.springdemo4.repository.AuditLogRepository
import spock.lang.Specification
import spock.lang.Subject

import java.time.LocalDateTime

class AuditLogServiceSpec extends Specification {

    AuditLogRepository auditLogRepository = Mock()
    AuditLogMapper auditLogMapper = Mock()

    @Subject
    AuditLogService auditLogService = new AuditLogService(auditLogRepository, auditLogMapper)

    def "saveLog: saves an entity with the given message and a creation time"() {
        when:
        auditLogService.saveLog('Transfer attempted')

        then:
        1 * auditLogRepository.save({ AuditLogEntity e ->
            e.message == 'Transfer attempted' && e.createdAt != null
        })
    }

    def "getAll: maps every log entity to a response"() {
        given:
        def e1 = AuditLogEntity.builder().id(1L).message('a').createdAt(LocalDateTime.now()).build()
        def e2 = AuditLogEntity.builder().id(2L).message('b').createdAt(LocalDateTime.now()).build()
        def r1 = new AuditLogResponse(1L, 'a', e1.createdAt)
        def r2 = new AuditLogResponse(2L, 'b', e2.createdAt)
        auditLogRepository.findAll() >> [e1, e2]
        auditLogMapper.toResponse(e1) >> r1
        auditLogMapper.toResponse(e2) >> r2

        expect:
        auditLogService.getAll() == [r1, r2]
    }

    def "getAll: returns an empty list when there are no logs"() {
        given:
        auditLogRepository.findAll() >> []

        expect:
        auditLogService.getAll().isEmpty()
    }
}