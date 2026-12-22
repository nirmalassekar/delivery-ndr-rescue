
package com.nirmala.deliveryndrrescue.repository;

import com.nirmala.deliveryndrrescue.NdrEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NdrEventRepository extends JpaRepository<NdrEvent, String> {

    boolean existsByAwb(String awb);
}
