package com.littlesteps.core.service;

import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;
import java.util.ArrayList;
import java.util.List;

/**
 * Photos and supply flags (stories T-E3, P-E4.US3, T-E4).
 *  - A photo can't be shared while any tagged child lacks an active Media consent.
 *  - Parents can withdraw or give media consent at any time.
 *  - Supplies: "bring" flags go on tonight's reminder, "take home" flags go on the pick-up checklist.
 */
public class MediaService {
    private final ServiceContext ctx;
    private final NotificationService notify;
    public MediaService(ServiceContext ctx, NotificationService notify) { this.ctx = ctx; this.notify = notify; }

    public boolean hasMediaConsent(long childId) { return ctx.meds.activeConsent(childId, "Media", ctx.today()) != null; }

    public long sharePhoto(Session s, List<Long> childIds, String caption) {
        s.require("Teacher");
        if (childIds == null || childIds.isEmpty()) throw new RuleViolation("NO_TAGS", "Tag every child you can see in the photo.");
        List<String> blocked = new ArrayList<>();
        for (long id : childIds) {
            Row c = ctx.children.get(id);
            s.requireAccessTo(c);
            if (!hasMediaConsent(id)) blocked.add(c.str("first_name"));
        }
        if (!blocked.isEmpty())
            throw new RuleViolation("NO_MEDIA_CONSENT", "Can't share: " + String.join(", ", blocked) + (blocked.size() > 1 ? "'s families haven't" : "'s family hasn't") + " given photo consent. Crop them out and untag, or retake.");
        long mediaId = ctx.care.insertMedia(s.staffId, "Photo", "photo://art-table", ctx.now(), caption);
        for (long id : childIds) {
            ctx.care.tag(mediaId, id);
            notify.toGuardiansOfChild(id, "media", "New photo of " + ctx.children.get(id).str("first_name"), caption);
        }
        return mediaId;
    }

    public void setConsent(Session s, long childId, boolean allowed) {
        s.require("Parent");
        s.requireAccessTo(ctx.children.get(childId));
        if (allowed) {
            if (!hasMediaConsent(childId)) ctx.meds.insertConsent(childId, s.guardianId, "Media", ctx.today(), null, s.displayName);
        } else {
            ctx.meds.withdrawConsents(childId, "Media");
        }
    }

    /** kind is "bring" or "take". */
    public long flagSupply(Session s, long childId, String kind, String item) {
        s.require("Teacher");
        s.requireAccessTo(ctx.children.get(childId));
        if (CheckInService.blank(item)) throw new RuleViolation("NO_ITEM", "Choose an item.");
        for (Row f : ctx.care.openFlags(childId))
            if (f.str("item").toLowerCase(java.util.Locale.ROOT).contains(item.toLowerCase(java.util.Locale.ROOT))) throw new RuleViolation("DUPLICATE", item + " is already flagged today.");
        return ctx.care.insertFlag(childId, item, "bring".equals(kind) ? "Bring" : "Take home", ctx.today());
    }
}
