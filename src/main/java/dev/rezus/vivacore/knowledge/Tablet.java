package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.knowledge.net.TabletNetwork;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.zhiva.Zhiva;
import dev.rezus.vivacore.zhiva.ZhivaState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;

/**
 * Планшет знаний, серверная часть (задача 13; заметка «07 Книга знаний», в «09 Тесты» своего номера нет). Экран ничего
 * не решает: просит открыть — сервер собирает данные именно этого игрока; заметку проверяет и хранит сервер.
 */
public final class Tablet {
    private Tablet() {}

    /** Страницы, кроме id знания. «@» в id знания быть не может. */
    public static final String PAGE_MAIN = "", PAGE_TRIAL = "@trial", PAGE_ZHIVA = "@zhiva", PAGE_JOURNAL = "@journal";

    /** Открыть экран у игрока. false — у клиента нет нашего канала. */
    public static boolean open(ServerPlayer p, String page) {
        if (!TabletNetwork.canReceive(p)) return false;
        TabletNetwork.send(p, state(p, page));
        return true;
    }

    /** Данные для экрана. Первый вызов после правды о Живе включает «маска спадает» и запоминает, что она показана. */
    public static TabletNetwork.State state(ServerPlayer p, String page) {
        TabletData data = p.getData(VivaRegistries.TABLET_DATA);
        boolean revealed = Zhiva.state(p) == ZhivaState.REVEALED;
        boolean unmask = revealed && !data.maskFallen();
        // правду «отозвали» командой — маска снова на месте
        if (revealed != data.maskFallen()) p.setData(VivaRegistries.TABLET_DATA, data.withMaskFallen(revealed));

        KnowledgeIndex index = KnowledgeManager.index(p.server);
        int stage = ServerStage.get(p.server);
        Map<String, String> notes = new HashMap<>();
        List<TabletNetwork.Progress> progress = new ArrayList<>();
        for (Knowledge k : index.shown()) {
            if (KnowledgeManager.knows(p.getUUID(), k)) {
                String note = data.notes().get(k.id());
                if (note != null) notes.put(k.id(), note);
            } else if (k.stage() <= stage && k.feat() != null) { // счёт подвига виден заранее (Батыр 22.12)
                progress.add(new TabletNetwork.Progress(k.id(), k.feat().shown(Feats.value(p, k)), k.feat().shownGoal()));
            } else if (k.stage() <= stage && k.hasRule(LearnRule.Type.INGREDIENTS)) {
                KnowledgeRecipes.Progress pr = Learning.progress(p, k);
                if (pr.total() > 0) progress.add(new TabletNetwork.Progress(k.id(), pr.found(), pr.total()));
            }
        }
        List<String> missing = StageTrial.missing(p.server, stage).stream().map(Knowledge::id).toList();
        int required = StageTrial.requiredFor(index.skillsOf(stage).size(), stage);
        dev.rezus.vivacore.journal.Journal.checkBond(p);
        var opened = dev.rezus.vivacore.journal.Journal.opened(p);
        List<TabletNetwork.Page> journal = new ArrayList<>();
        // закрытые записи экрану не отправляем, только сколько их всего в разделе
        for (var e : dev.rezus.vivacore.journal.Journal.entries()) {
            // за ранний поход запись не обязательна, а позже её не получить: пустого места в списке не показываем
            if (e.source().equals(dev.rezus.vivacore.journal.Journal.EARLY) && !opened.contains(e.id())) continue;
            journal.add(new TabletNetwork.Page(opened.contains(e.id()) ? e.id() : "", e.section().ordinal(), e.stage()));
        }
        var homes = dev.rezus.vivacore.builder.HomeTrial.open(p.server) ? dev.rezus.vivacore.builder.HomeTrial.status(p.server) : null;
        return new TabletNetwork.State(page, revealed, unmask, stage, notes, progress, missing, required, journal,
                java.util.Optional.ofNullable(dev.rezus.vivacore.village.Village.point(p.server)),
                dev.rezus.vivacore.project.RodTrial.progress(p.server), dev.rezus.vivacore.project.RodTrial.need(),
                p.getData(VivaRegistries.KNOWLEDGE_QUEUE).ids(),
                homes == null ? -1 : homes.have(), homes == null ? 0 : homes.need(),
                homes == null ? List.of() : dev.rezus.vivacore.builder.HomeTrial.homeless(p.server),
                java.util.Optional.ofNullable(dev.rezus.vivacore.stage.Milestones.mark(p, dev.rezus.vivacore.structures.SiteType.LAB)),
                java.util.Optional.ofNullable(dev.rezus.vivacore.stage.Milestones.mark(p, dev.rezus.vivacore.structures.SiteType.NEXUS)),
                dev.rezus.vivacore.project.Project.left(p.server));
    }

    /** Личная заметка — только к изученному. Вернёт, что сохранено, или null, если нельзя. */
    @javax.annotation.Nullable
    public static String setNote(ServerPlayer p, String id, String raw) {
        Knowledge k = KnowledgeManager.index(p.server).get(id);
        if (k == null || !KnowledgeManager.knows(p.getUUID(), k)) return null;
        String text = clean(raw);
        p.setData(VivaRegistries.TABLET_DATA, p.getData(VivaRegistries.TABLET_DATA).withNote(id, text));
        return text;
    }

    /** Без § и управляющих символов, не длиннее knowledge.noteLength; эмодзи пополам не режем. */
    static String clean(String raw) {
        String s = StringUtil.filterText(raw).strip();
        int max = VivaConfig.knowledgeNoteLength();
        if (s.length() <= max) return s;
        return s.substring(0, Character.isHighSurrogate(s.charAt(max - 1)) ? max - 1 : max).strip();
    }
}
