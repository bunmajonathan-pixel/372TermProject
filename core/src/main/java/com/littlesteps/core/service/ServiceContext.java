package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.repo.*;

/** Shared wiring for the service layer: the database, the clock and every repository. */
public class ServiceContext {
    public final Db db;
    public final Clock clock;
    public final ChildRepository children;
    public final GuardianRepository guardians;
    public final AttendanceRepository attendance;
    public final ActivityRepository activities;
    public final MedicationRepository meds;
    public final IncidentRepository incidents;
    public final CommsRepository comms;
    public final CareRepository care;
    public final BillingRepository billing;
    public final OpsRepository ops;

    public ServiceContext(Db db, Clock clock) {
        this.db = db;
        this.clock = clock;
        children = new ChildRepository(db);
        guardians = new GuardianRepository(db);
        attendance = new AttendanceRepository(db);
        activities = new ActivityRepository(db);
        meds = new MedicationRepository(db);
        incidents = new IncidentRepository(db);
        comms = new CommsRepository(db);
        care = new CareRepository(db);
        billing = new BillingRepository(db);
        ops = new OpsRepository(db);
    }

    public String now() { return clock.nowIso(); }
    public String today() { return clock.todayIso(); }
}
