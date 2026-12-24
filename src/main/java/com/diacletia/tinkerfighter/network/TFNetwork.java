package com.diacletia.tinkerfighter.network;

import com.diacletia.tinkerfighter.TinkerFighter;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;

/**
 * 版本隔离：Forge 登录握手时，客户端和服务端互相核对 tinkerfighter:version 通道的协议号。
 * 协议号包含发行版本和联机修订号，区分同版本号的旧内测包。
 * 两边版本不同，或者有一边没装本模组，都会被拒绝连接；
 * 断开界面会列出“匠魂竞技场”和双方各自的版本。
 * 这个通道不发任何包，只用来握手核对。
 */
public final class TFNetwork
{
    public static final ResourceLocation VERSION_CHANNEL = TinkerFighter.getResource("version");
    // 0.2.14 早期内测包只发送发行版本。相同发行版本再次出现不兼容改动时递增修订号。
    private static final int REVISION = 2;

    private static String protocol = "";

    private TFNetwork() {}

    /** 模组构造时调用一次：Forge 加载结束后就不能再注册通道 */
    public static void init(String release)
    {
        protocol = release + "+r" + REVISION;
        NetworkRegistry.ChannelBuilder.named(VERSION_CHANNEL)
                .networkProtocolVersion(TFNetwork::protocol)
                .clientAcceptedVersions(TFNetwork::accepts)
                .serverAcceptedVersions(TFNetwork::accepts)
                .eventNetworkChannel();
    }

    /** 本端发给对方的完整握手协议号 */
    public static String protocol()
    {
        return protocol;
    }

    /** 只接受完全相同的发行版本；对方没装本模组（ABSENT）或是原版端（ALLOWVANILLA）都不接受 */
    public static boolean accepts(String remote)
    {
        return protocol.equals(remote);
    }
}
