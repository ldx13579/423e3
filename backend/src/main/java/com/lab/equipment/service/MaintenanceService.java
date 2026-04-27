package com.lab.equipment.service;

import com.lab.equipment.entity.Device;
import com.lab.equipment.entity.MaintenanceRecord;
import com.lab.equipment.entity.MaintenanceRecord.MaintenanceStatus;
import com.lab.equipment.entity.MaintenanceRecord.MaintenanceType;
import com.lab.equipment.entity.Notification.NotificationType;
import com.lab.equipment.entity.User;
import com.lab.equipment.repository.DeviceRepository;
import com.lab.equipment.repository.MaintenanceRecordRepository;
import com.lab.equipment.repository.UserRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

@Service
public class MaintenanceService {
    
    @Autowired
    private MaintenanceRecordRepository maintenanceRecordRepository;
    
    @Autowired
    private DeviceRepository deviceRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private NotificationService notificationService;
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MaintenanceCostSummary {
        private Long deviceId;
        private String deviceName;
        private String deviceCode;
        private Long totalRecords;
        private Long completedRecords;
        private Long routineCount;
        private Long preventiveCount;
        private Long correctiveCount;
        private Long emergencyCount;
        private BigDecimal totalCost;
        private BigDecimal avgCost;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyCostData {
        private int year;
        private int month;
        private Long recordCount;
        private BigDecimal totalCost;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CostAnalysisReport {
        private String period;
        private BigDecimal totalCost;
        private Long totalRecords;
        private BigDecimal avgCostPerRecord;
        private Map<String, Long> typeDistribution;
        private Map<String, BigDecimal> typeCostDistribution;
        private List<MonthlyCostData> monthlyTrend;
        private List<MaintenanceCostSummary> topDevicesByCost;
    }
    
    public Page<MaintenanceRecord> findAll(Pageable pageable, Long deviceId, 
                                             MaintenanceStatus status, MaintenanceType type) {
        Specification<MaintenanceRecord> spec = Specification.where(null);
        
        if (deviceId != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("device").get("id"), deviceId));
        }
        
        if (status != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("status"), status));
        }
        
        if (type != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("type"), type));
        }
        
        return maintenanceRecordRepository.findAll(spec, pageable);
    }
    
    public Optional<MaintenanceRecord> findById(Long id) {
        return maintenanceRecordRepository.findById(id);
    }
    
    public List<MaintenanceRecord> findByDeviceId(Long deviceId) {
        return maintenanceRecordRepository.findByDeviceId(deviceId);
    }
    
    public List<MaintenanceRecord> getMaintenanceHistory(Long deviceId) {
        List<MaintenanceRecord> records = maintenanceRecordRepository.findByDeviceId(deviceId);
        records.sort(Comparator.comparing(MaintenanceRecord::getScheduledDate).reversed());
        return records;
    }
    
    @Transactional
    public MaintenanceRecord create(MaintenanceRecord record, Long deviceId) {
        if (record.getScheduledDate() == null) {
            throw new RuntimeException("计划时间不能为空");
        }
        
        if (record.getScheduledDate().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("计划时间必须在当前时间之后");
        }
        
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new RuntimeException("设备不存在"));
        
        record.setDevice(device);
        record.setStatus(MaintenanceStatus.SCHEDULED);
        
        return maintenanceRecordRepository.save(record);
    }
    
    @Transactional
    public MaintenanceRecord update(Long id, MaintenanceRecord updated) {
        MaintenanceRecord record = maintenanceRecordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("维修记录不存在"));
        
        if (updated.getScheduledDate() != null) {
            if (updated.getScheduledDate().isBefore(LocalDateTime.now())) {
                throw new RuntimeException("计划时间必须在当前时间之后");
            }
            record.setScheduledDate(updated.getScheduledDate());
        }
        if (updated.getType() != null) {
            record.setType(updated.getType());
        }
        if (updated.getDescription() != null) {
            record.setDescription(updated.getDescription());
        }
        if (updated.getNotes() != null) {
            record.setNotes(updated.getNotes());
        }
        
        return maintenanceRecordRepository.save(record);
    }
    
    @Transactional
    public MaintenanceRecord startMaintenance(Long id, Long performedById) {
        MaintenanceRecord record = maintenanceRecordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("维修记录不存在"));
        
        if (record.getStatus() != MaintenanceStatus.SCHEDULED) {
            throw new RuntimeException("该维修计划状态不允许开始");
        }
        
        User performedBy = userRepository.findById(performedById)
                .orElseThrow(() -> new RuntimeException("执行人不存在"));
        
        Device device = record.getDevice();
        record.setPreviousDeviceStatus(device.getStatus());
        record.setStatus(MaintenanceStatus.IN_PROGRESS);
        record.setPerformedBy(performedBy);
        record.setActualDate(LocalDateTime.now());
        
        device.setStatus(Device.DeviceStatus.MAINTENANCE);
        deviceRepository.save(device);
        
        return maintenanceRecordRepository.save(record);
    }
    
    @Transactional
    public MaintenanceRecord completeMaintenance(Long id, String description, 
                                                   BigDecimal cost, String notes) {
        MaintenanceRecord record = maintenanceRecordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("维修记录不存在"));
        
        if (record.getStatus() != MaintenanceStatus.IN_PROGRESS) {
            throw new RuntimeException("该维修计划状态不允许完成");
        }
        
        record.setStatus(MaintenanceStatus.COMPLETED);
        record.setDescription(description);
        if (cost != null) {
            record.setCost(cost);
        }
        record.setNotes(notes);
        
        Device device = record.getDevice();
        device.setLastMaintenanceDate(LocalDateTime.now());
        device.setStatus(record.getPreviousDeviceStatus() != null ? 
                record.getPreviousDeviceStatus() : Device.DeviceStatus.AVAILABLE);
        deviceRepository.save(device);
        
        return maintenanceRecordRepository.save(record);
    }
    
    @Transactional
    public MaintenanceRecord cancel(Long id, String reason) {
        MaintenanceRecord record = maintenanceRecordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("维修记录不存在"));
        
        MaintenanceStatus oldStatus = record.getStatus();
        
        if (oldStatus != MaintenanceStatus.SCHEDULED && 
            oldStatus != MaintenanceStatus.IN_PROGRESS) {
            throw new RuntimeException("该维修计划状态不允许取消");
        }
        
        record.setStatus(MaintenanceStatus.CANCELLED);
        record.setNotes(reason);
        
        if (oldStatus == MaintenanceStatus.IN_PROGRESS) {
            Device device = record.getDevice();
            device.setStatus(record.getPreviousDeviceStatus() != null ? 
                    record.getPreviousDeviceStatus() : Device.DeviceStatus.AVAILABLE);
            deviceRepository.save(device);
        }
        
        return maintenanceRecordRepository.save(record);
    }
    
    public MaintenanceCostSummary getDeviceCostSummary(Long deviceId) {
        List<MaintenanceRecord> records = getMaintenanceHistory(deviceId);
        
        MaintenanceCostSummary summary = new MaintenanceCostSummary();
        if (records.isEmpty()) {
            Device device = deviceRepository.findById(deviceId).orElse(null);
            if (device != null) {
                summary.setDeviceId(deviceId);
                summary.setDeviceName(device.getName());
                summary.setDeviceCode(device.getDeviceCode());
            }
            summary.setTotalRecords(0L);
            summary.setCompletedRecords(0L);
            summary.setTotalCost(BigDecimal.ZERO);
            summary.setAvgCost(BigDecimal.ZERO);
            return summary;
        }
        
        Device device = records.get(0).getDevice();
        summary.setDeviceId(deviceId);
        summary.setDeviceName(device.getName());
        summary.setDeviceCode(device.getDeviceCode());
        
        summary.setTotalRecords((long) records.size());
        
        long completedCount = records.stream()
                .filter(r -> r.getStatus() == MaintenanceStatus.COMPLETED)
                .count();
        summary.setCompletedRecords(completedCount);
        
        summary.setRoutineCount(countByType(records, MaintenanceType.ROUTINE));
        summary.setPreventiveCount(countByType(records, MaintenanceType.PREVENTIVE));
        summary.setCorrectiveCount(countByType(records, MaintenanceType.CORRECTIVE));
        summary.setEmergencyCount(countByType(records, MaintenanceType.EMERGENCY));
        
        BigDecimal totalCost = records.stream()
                .filter(r -> r.getStatus() == MaintenanceStatus.COMPLETED && r.getCost() != null)
                .map(MaintenanceRecord::getCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        summary.setTotalCost(totalCost);
        
        if (completedCount > 0) {
            summary.setAvgCost(totalCost.divide(BigDecimal.valueOf(completedCount), 2, RoundingMode.HALF_UP));
        } else {
            summary.setAvgCost(BigDecimal.ZERO);
        }
        
        return summary;
    }
    
    private long countByType(List<MaintenanceRecord> records, MaintenanceType type) {
        return records.stream()
                .filter(r -> r.getType() == type)
                .count();
    }
    
    public CostAnalysisReport generateCostAnalysisReport(int year, Integer month) {
        CostAnalysisReport report = new CostAnalysisReport();
        
        LocalDateTime startDate;
        LocalDateTime endDate;
        String period;
        
        if (month != null) {
            YearMonth ym = YearMonth.of(year, month);
            startDate = ym.atDay(1).atStartOfDay();
            endDate = ym.atEndOfMonth().atTime(23, 59, 59);
            period = year + "年" + month + "月";
        } else {
            startDate = LocalDate.of(year, 1, 1).atStartOfDay();
            endDate = LocalDate.of(year, 12, 31).atTime(23, 59, 59);
            period = year + "年度";
        }
        
        report.setPeriod(period);
        
        List<MaintenanceRecord> completedRecords = maintenanceRecordRepository.findAll(
                (root, query, cb) -> {
                    Specification<MaintenanceRecord> spec = Specification.where(
                            (r, q, c) -> c.equal(r.get("status"), MaintenanceStatus.COMPLETED)
                    ).and((r, q, c) -> c.between(r.get("actualDate"), startDate, endDate));
                    return spec.toPredicate(root, query, cb);
                }
        );
        
        report.setTotalRecords((long) completedRecords.size());
        
        BigDecimal totalCost = completedRecords.stream()
                .filter(r -> r.getCost() != null)
                .map(MaintenanceRecord::getCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        report.setTotalCost(totalCost);
        
        if (!completedRecords.isEmpty()) {
            report.setAvgCostPerRecord(totalCost.divide(
                    BigDecimal.valueOf(completedRecords.size()), 2, RoundingMode.HALF_UP));
        } else {
            report.setAvgCostPerRecord(BigDecimal.ZERO);
        }
        
        Map<String, Long> typeDistribution = new LinkedHashMap<>();
        Map<String, BigDecimal> typeCostDistribution = new LinkedHashMap<>();
        
        for (MaintenanceType type : MaintenanceType.values()) {
            long count = completedRecords.stream()
                    .filter(r -> r.getType() == type)
                    .count();
            if (count > 0) {
                typeDistribution.put(type.name(), count);
                
                BigDecimal cost = completedRecords.stream()
                        .filter(r -> r.getType() == type && r.getCost() != null)
                        .map(MaintenanceRecord::getCost)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                typeCostDistribution.put(type.name(), cost);
            }
        }
        report.setTypeDistribution(typeDistribution);
        report.setTypeCostDistribution(typeCostDistribution);
        
        List<MonthlyCostData> monthlyTrend = new ArrayList<>();
        if (month == null) {
            for (int m = 1; m <= 12; m++) {
                YearMonth ym = YearMonth.of(year, m);
                LocalDateTime monthStart = ym.atDay(1).atStartOfDay();
                LocalDateTime monthEnd = ym.atEndOfMonth().atTime(23, 59, 59);
                
                long count = completedRecords.stream()
                        .filter(r -> r.getActualDate() != null &&
                                !r.getActualDate().isBefore(monthStart) &&
                                !r.getActualDate().isAfter(monthEnd))
                        .count();
                
                BigDecimal cost = completedRecords.stream()
                        .filter(r -> r.getActualDate() != null &&
                                !r.getActualDate().isBefore(monthStart) &&
                                !r.getActualDate().isAfter(monthEnd) &&
                                r.getCost() != null)
                        .map(MaintenanceRecord::getCost)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                
                if (count > 0 || cost.compareTo(BigDecimal.ZERO) > 0) {
                    monthlyTrend.add(new MonthlyCostData(year, m, count, cost));
                }
            }
        }
        report.setMonthlyTrend(monthlyTrend);
        
        Map<Long, List<MaintenanceRecord>> deviceRecordsMap = new LinkedHashMap<>();
        for (MaintenanceRecord record : completedRecords) {
            if (record.getDevice() != null) {
                deviceRecordsMap.computeIfAbsent(record.getDevice().getId(), 
                        k -> new ArrayList<>()).add(record);
            }
        }
        
        List<MaintenanceCostSummary> deviceSummaries = new ArrayList<>();
        for (Map.Entry<Long, List<MaintenanceRecord>> entry : deviceRecordsMap.entrySet()) {
            MaintenanceCostSummary summary = getDeviceCostSummary(entry.getKey());
            deviceSummaries.add(summary);
        }
        
        deviceSummaries.sort((a, b) -> b.getTotalCost().compareTo(a.getTotalCost()));
        report.setTopDevicesByCost(deviceSummaries.subList(0, Math.min(10, deviceSummaries.size())));
        
        return report;
    }
    
    @Scheduled(cron = "0 0 8 * * ?")
    @Transactional
    public void checkMaintenanceReminders() {
        LocalDateTime start = LocalDate.now().atStartOfDay();
        LocalDateTime end = start.plusDays(3);
        
        List<MaintenanceRecord> upcoming = maintenanceRecordRepository
                .findByScheduledDateBetweenAndStatus(start, end, MaintenanceStatus.SCHEDULED);
        
        for (MaintenanceRecord record : upcoming) {
            if (record.getScheduledDate().isBefore(LocalDateTime.now())) {
                continue;
            }
            
            Device device = record.getDevice();
            User responsiblePerson = device.getResponsiblePerson();
            
            if (responsiblePerson != null) {
                notificationService.createNotification(
                        responsiblePerson,
                        NotificationType.MAINTENANCE_REMINDER,
                        "设备保养提醒",
                        "设备 " + device.getName() + " 计划于 " + record.getScheduledDate() + " 进行保养",
                        "MaintenanceRecord",
                        record.getId()
                );
            }
        }
    }
}
