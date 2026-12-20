package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;

public class IndexFilter {

    private boolean active;
    private boolean rewards;

    public boolean active() {
        return active;
    }

    public boolean rewards() {
        return rewards;
    }

    public void toggleActive() {
        active = !active;
        rewards = false;
    }

    public void toggleRewards() {
        rewards = !rewards;
        active = false;
    }

    public boolean isEmpty() {
        return !active && !rewards;
    }

    public boolean shows(Library library, String id, Quest quest) {
        QuestProgress progress = ClientLibrary.progress(id);
        return !library.isHidden(id, ClientLibrary::progress) && (isEmpty()
                || active && !progress.complete() && library.unlocked(id, ClientLibrary::progress)
                || rewards && progress.canClaim(quest));
    }
}
