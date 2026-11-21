package org.example.springdemo4.service

import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.User
import spock.lang.Specification
import spock.lang.Subject

import java.nio.charset.StandardCharsets
import java.time.Instant

class JwtServiceSpec extends Specification {

    static final String SECRET = 'CHANGE_ME_TO_A_LONG_RANDOM_SECRET_32CHARS_MIN'

    @Subject
    JwtService jwtService = new JwtService()

    def ali = new User('ali', 'x', [new SimpleGrantedAuthority('ROLE_USER')])
    def vali = new User('vali', 'x', [new SimpleGrantedAuthority('ROLE_USER')])

    def "extracts the username from an access token"() {
        given:
        def token = jwtService.generateAccessToken(ali)

        expect:
        jwtService.extractUsername(token) == 'ali'
    }

    def "an access token is valid as an access token"() {
        expect:
        jwtService.isAccessTokenValid(jwtService.generateAccessToken(ali), ali)
    }

    def "a refresh token is valid as a refresh token"() {
        expect:
        jwtService.isRefreshTokenValid(jwtService.generateRefreshToken(ali), ali)
    }

    def "a refresh token is rejected as an access token"() {
        expect:
        !jwtService.isAccessTokenValid(jwtService.generateRefreshToken(ali), ali)
    }

    def "an access token is rejected as a refresh token"() {
        expect:
        !jwtService.isRefreshTokenValid(jwtService.generateAccessToken(ali), ali)
    }

    def "a token is invalid for a different user"() {
        given:
        def token = jwtService.generateAccessToken(ali)

        expect:
        !jwtService.isAccessTokenValid(token, vali)
    }

    def "an expired token throws ExpiredJwtException"() {
        given:
        def expired = Jwts.builder()
                .subject('ali')
                .claim('type', 'access')
                .issuedAt(Date.from(Instant.now().minusSeconds(120)))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact()

        when:
        jwtService.extractUsername(expired)

        then:
        thrown(ExpiredJwtException)
    }

    def "a token signed with a different key throws JwtException"() {
        given:
        def forged = Jwts.builder()
                .subject('ali')
                .claim('type', 'access')
                .expiration(Date.from(Instant.now().plusSeconds(600)))
                .signWith(Keys.hmacShaKeyFor('ANOTHER_LONG_RANDOM_SECRET_KEY_FOR_TEST_123'.getBytes(StandardCharsets.UTF_8)))
                .compact()

        when:
        jwtService.extractUsername(forged)

        then:
        thrown(JwtException)
    }

    def "a garbage string throws JwtException"() {
        when:
        jwtService.extractUsername('not-a-jwt')

        then:
        thrown(JwtException)
    }
}