package org.jitsi.jigasi.osgi;

import org.junit.Test;

import static org.junit.Assert.*;

public class JigasiBundleConfigTest
{
    @Test
    public void excludesDesktopSystemActivityListenerWhileKeepingReconnect()
    {
        boolean hasSysActivity = false;
        boolean hasReconnect = false;
        for (String[] level : new JigasiBundleConfig().getBundlesImpl())
        {
            for (String bundle : level)
            {
                if (bundle.contains("sysactivity/SysActivityActivator")) hasSysActivity = true;
                if (bundle.contains("reconnectplugin/ReconnectPluginActivator")) hasReconnect = true;
            }
        }
        assertFalse("headless Jigasi must not load desktop DBus/sleep network listener", hasSysActivity);
        assertTrue("Jigasi still needs reconnect on real XMPP connection loss", hasReconnect);
    }
}
