package com.lab.equipment.repository;

import com.lab.equipment.entity.Borrowing;
import com.lab.equipment.entity.Borrowing.BorrowingStatus;
import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface BorrowingRepository extends JpaRepository<Borrowing, Long>, 
        JpaSpecificationExecutor<Borrowing> {
    
    List<Borrowing> findByUser(User user);
    List<Borrowing> findByDevice(Device device);
    List<Borrowing> findByStatus(BorrowingStatus status);
    List<Borrowing> findByUserId(Long userId);
    List<Borrowing> findByDeviceId(Long deviceId);
    
    @Query("SELECT b FROM Borrowing b WHERE b.dueDate < :today AND b.status = :status")
    List<Borrowing> findOverdueBorrowings(@Param("today") LocalDate today, 
                                            @Param("status") BorrowingStatus status);
    
    List<Borrowing> findByDueDateAndStatus(LocalDate dueDate, BorrowingStatus status);
}
