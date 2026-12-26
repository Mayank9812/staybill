package com.staybill.scheduler;

import com.staybill.service.BillService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BillOverdueScheduler {

    private static final Logger log = LoggerFactory.getLogger(BillOverdueScheduler.class);

    private final BillService billService;

    public BillOverdueScheduler(BillService billService) {
        this.billService = billService;
    }

    @Scheduled(cron = "0 0 0 * * *")
    public void markOverdueBillsDaily() {
        int updatedCount = billService.markOverdueBills();
        if (updatedCount > 0) {
            log.info("Marked {} bill(s) as OVERDUE", updatedCount);
        }
    }
}
