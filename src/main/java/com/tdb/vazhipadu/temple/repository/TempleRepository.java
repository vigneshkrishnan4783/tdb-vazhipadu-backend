package com.tdb.vazhipadu.temple.repository;

import com.tdb.vazhipadu.temple.domain.Temple;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TempleRepository extends JpaRepository<Temple, Long> {

    boolean existsByCode(String code);

    List<Temple> findAllByOrderByIdAsc();
}
