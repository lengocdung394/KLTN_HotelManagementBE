package iuh.fit.se.hotelmanagement_be.modular.auth.services.impl;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Account;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Customer;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Employee;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class JwtService {
    private final String secretKey;
    private final long expirationTime;

    public JwtService(
            @Value("${application.security.jwt.secret-key}") String secretKey,
            @Value("${application.security.jwt.expiration:86400000}") long expirationTime) {
        this.secretKey = secretKey;
        this.expirationTime = expirationTime;
    }

    private Key getSigningKey() {
        return Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Account account) {
        Map<String, Object> extraClaims = new HashMap<>();

        // 1. Xử lý trường hợp là Nhân viên / Admin
        if (account.getEmployee() != null) {
            Employee emp = account.getEmployee();
            extraClaims.put("fullName", emp.getFullName());
            extraClaims.put("phone", emp.getPhone());
            extraClaims.put("position", emp.getPosition());
            extraClaims.put("id", emp.getId()); // cai này là mã nhân viên

            // Lấy thông tin Hotel trực thuộc
            if (emp.getHotel() != null) {
                extraClaims.put("hotelId", emp.getHotel().getId());
                extraClaims.put("hotelName", emp.getHotel().getName());

            } else {
                // Super Admin (không thuộc chi nhánh nào)
                extraClaims.put("hotelId", null);
                extraClaims.put("hotelName", "Toàn hệ thống");

            }
        }
        // 2. Xử lý trường hợp là Khách hàng
        else if (account.getCustomer() != null) {
            Customer cust = account.getCustomer();
            extraClaims.put("fullName", cust.getFullName());
            extraClaims.put("phone", cust.getPhone());
            extraClaims.put("position", "Khách hàng");
            extraClaims.put("hotelId", null);
            extraClaims.put("hotelName", null);
            extraClaims.put("id", cust.getId());
        }
        else if (account.getDisplayName() != null && !account.getDisplayName().isBlank()) {
            extraClaims.put("fullName", account.getDisplayName());
            extraClaims.put("position", "Admin");
            extraClaims.put("hotelId", null);
            extraClaims.put("hotelName", "Toàn hệ thống");
            extraClaims.put("id", account.getId());
        }

        // 3. Đút danh sách Roles vào Token cho Frontend kiểm tra quyền
        if (account.getRoles() != null) {
            List<String> roles = account.getRoles().stream()
                    .map(Role::getCode)
                    .collect(Collectors.toList());
            extraClaims.put("roles", roles);
        }

        // 4. Build Token
        return Jwts.builder()
                .setClaims(extraClaims)
                .setSubject(account.getEmail())
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + expirationTime))
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    // 1. Trích xuất Username/Email từ Token
    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Long extractHotelId(String token) {
        return extractClaim(token, claims -> claims.get("hotelId", Long.class));
    }

    // 2. Kiểm tra Token có hợp lệ không
    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return username != null
                && username.equals(userDetails.getUsername())
                && !isTokenExpired(token);
    }

    private boolean isTokenExpired(String token) {
        Date exp = extractExpiration(token);
        return exp == null || !exp.after(new Date());
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(getSigningKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            return e.getClaims();
        }
    }
}