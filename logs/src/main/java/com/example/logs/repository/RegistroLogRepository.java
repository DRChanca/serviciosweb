package com.example.logs.repository;

import com.example.logs.model.RegistroLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistroLogRepository extends JpaRepository<RegistroLog, Long> {
}
