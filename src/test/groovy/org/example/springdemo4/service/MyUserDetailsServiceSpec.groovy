package org.example.springdemo4.service

import org.example.springdemo4.entity.RoleEntity
import org.example.springdemo4.entity.UserEntity
import org.example.springdemo4.repository.UserRepository
import org.springframework.security.core.userdetails.UsernameNotFoundException
import spock.lang.Specification
import spock.lang.Subject

class MyUserDetailsServiceSpec extends Specification {

    UserRepository userRepository = Mock()

    @Subject
    MyUserDetailsService service = new MyUserDetailsService(userRepository)

    def "returns UserDetails with username, password and roles when the user exists"() {
        given:
        def user = UserEntity.builder().id(1L).username('ali').password('ENCODED').build()
        user.addRole(RoleEntity.builder().name('ROLE_USER').build())
        user.addRole(RoleEntity.builder().name('ROLE_ADMIN').build())
        userRepository.findByUsername('ali') >> Optional.of(user)

        when:
        def result = service.loadUserByUsername('ali')

        then:
        result.username == 'ali'
        result.password == 'ENCODED'
        result.authorities*.authority as Set == ['ROLE_USER', 'ROLE_ADMIN'] as Set
    }

    def "returns empty authorities for a user without roles"() {
        given:
        userRepository.findByUsername('ali') >> Optional.of(
                UserEntity.builder().id(1L).username('ali').password('ENCODED').build())

        expect:
        service.loadUserByUsername('ali').authorities.isEmpty()
    }

    def "throws UsernameNotFoundException when the user does not exist"() {
        given:
        userRepository.findByUsername('ghost') >> Optional.empty()

        when:
        service.loadUserByUsername('ghost')

        then:
        def e = thrown(UsernameNotFoundException)
        e.message == 'User not found: ghost'
    }
}