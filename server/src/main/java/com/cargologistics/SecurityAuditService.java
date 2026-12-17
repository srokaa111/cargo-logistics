package com.cargologistics;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SecurityAuditService {
    private final JdbcTemplate jdbc;

    public SecurityAuditService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String clientIp, String source, String destination, String category) {
        jdbc.update("""
                INSERT INTO security_event(client_ip, source_code, destination_code, category)
                VALUES (?, ?, ?, ?)
                """, clientIp, source, destination, category);
    }
}
