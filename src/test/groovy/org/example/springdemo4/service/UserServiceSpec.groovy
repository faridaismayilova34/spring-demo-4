package org.example.springdemo4.service

import org.example.springdemo4.dto.request.AddRoleRequest
import org.example.springdemo4.dto.request.CreateUserRequest
import org.example.springdemo4.dto.response.UserResponse
import org.example.springdemo4.entity.RoleEntity
import org.example.springdemo4.entity.UserEntity
import org.example.springdemo4.exception.AlreadyExistsException
import org.example.springdemo4.exception.NotFoundException
import org.example.springdemo4.mapper.UserMapper
import org.example.springdemo4.repository.UserRepository
import org.springframework.security.crypto.password.PasswordEncoder
import spock.lang.Specification
import spock.lang.Subject

class UserServiceSpec extends Specification {

    UserRepository userRepository = Mock()
    PasswordEncoder passwordEncoder = Mock()
    UserMapper userMapper = Mock()

    @Subject
    UserService userService = new UserService(userRepository, passwordEncoder, userMapper)

    def userWithRoles(String... roles) {
        def user = UserEntity.builder().id(1L).username('ali').password('ENCODED').build()
        roles.each { user.addRole(RoleEntity.builder().name(it).build()) }
        user
    }

    // ---------- createUser ----------

    def "createUser: encodes the password and assigns ROLE_USER"() {
        given:
        def request = new CreateUserRequest('ali', 'Passw0rd!')
        def expected = new UserResponse(1L, 'ali', ['ROLE_USER'])
        UserEntity savedUser
        userRepository.existsByUsername('ali') >> false
        passwordEncoder.encode('Passw0rd!') >> 'ENCODED'
        userMapper.toResponse(_ as UserEntity) >> expected

        when:
        def result = userService.createUser(request)

        then:
        1 * userRepository.save(_ as UserEntity) >> { UserEntity u -> savedUser = u; return u }
        savedUser.username == 'ali'
        savedUser.password == 'ENCODED'
        savedUser.roles*.name == ['ROLE_USER']
        result == expected
    }

    def "createUser: throws AlreadyExistsException and neither encodes nor saves when the username is taken"() {
        given:
        userRepository.existsByUsername('ali') >> true

        when:
        userService.createUser(new CreateUserRequest('ali', 'Passw0rd!'))

        then:
        def e = thrown(AlreadyExistsException)
        e.message == "User with username 'ali' already exists"
        0 * passwordEncoder.encode(_)
        0 * userRepository.save(_)
    }

    // ---------- addRole ----------

    def "addRole: adds a new role to the user"() {
        given:
        def user = userWithRoles('ROLE_USER')
        def expected = new UserResponse(1L, 'ali', ['ROLE_USER', 'ROLE_ADMIN'])
        userRepository.findById(1L) >> Optional.of(user)
        userMapper.toResponse(user) >> expected

        when:
        def result = userService.addRole(1L, new AddRoleRequest('ROLE_ADMIN'))

        then:
        1 * userRepository.save(user) >> user
        user.roles*.name == ['ROLE_USER', 'ROLE_ADMIN']
        result == expected
    }

    def "addRole: throws NotFoundException when the user does not exist"() {
        given:
        userRepository.findById(99L) >> Optional.empty()

        when:
        userService.addRole(99L, new AddRoleRequest('ROLE_ADMIN'))

        then:
        def e = thrown(NotFoundException)
        e.message == 'User not found: 99'
        0 * userRepository.save(_)
    }

    def "addRole: throws AlreadyExistsException when the user already has the role"() {
        given:
        userRepository.findById(1L) >> Optional.of(userWithRoles('ROLE_USER', 'ROLE_ADMIN'))

        when:
        userService.addRole(1L, new AddRoleRequest('ROLE_ADMIN'))

        then:
        def e = thrown(AlreadyExistsException)
        e.message == "User 'ali' already has role ROLE_ADMIN"
        0 * userRepository.save(_)
    }
}