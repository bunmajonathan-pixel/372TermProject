package com.littlesteps.core.service;

/** The whole service layer, wired together. */
public class Services {
    public final ServiceContext ctx;
    public final NotificationService notify;
    public final AuthService auth;
    public final RatioService ratio;
    public final CheckInService checkin;
    public final CareService care;
    public final MedicationService meds;
    public final IncidentService incidents;
    public final PickupService pickup;
    public final MediaService media;
    public final CommsService comms;
    public final BillingService billing;
    public final AdminService admin;
    public final StateService state;

    public Services(ServiceContext ctx) {
        this.ctx = ctx;
        notify = new NotificationService(ctx);
        auth = new AuthService(ctx);
        ratio = new RatioService(ctx, notify);
        checkin = new CheckInService(ctx, notify, ratio);
        care = new CareService(ctx);
        meds = new MedicationService(ctx, notify);
        incidents = new IncidentService(ctx, notify);
        pickup = new PickupService(ctx, notify, ratio);
        media = new MediaService(ctx, notify);
        comms = new CommsService(ctx, notify);
        billing = new BillingService(ctx, notify);
        admin = new AdminService(ctx);
        state = new StateService(ctx, this);
    }
}
