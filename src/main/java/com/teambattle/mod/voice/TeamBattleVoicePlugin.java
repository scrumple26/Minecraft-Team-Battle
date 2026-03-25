package com.teambattle.mod.voice;

import com.teambattle.mod.TeamBattleMod;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.PlayerConnectedEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;

@VoicechatPlugin
public class TeamBattleVoicePlugin implements VoicechatPlugin {

    @Override
    public String getPluginId() {
        return TeamBattleMod.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi api) {
        VoiceChatManager.get().setApi(api);
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(PlayerConnectedEvent.class, e -> {
            if (e.getApi() instanceof VoicechatServerApi serverApi) {
                VoiceChatManager.get().setServerApi(serverApi);
                VoiceChatManager.get().onPlayerConnected(e.getConnection());
            }
        });
        registration.registerEvent(PlayerDisconnectedEvent.class, e -> {
            VoiceChatManager.get().onPlayerDisconnected(e.getConnection());
        });
    }
}
