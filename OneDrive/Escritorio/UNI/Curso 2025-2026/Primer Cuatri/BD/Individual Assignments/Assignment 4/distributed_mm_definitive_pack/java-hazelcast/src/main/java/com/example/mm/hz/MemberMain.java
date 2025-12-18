package com.example.mm.hz;

import com.hazelcast.config.Config;
import com.hazelcast.config.JoinConfig;
import com.hazelcast.core.Hazelcast;

import java.util.Arrays;

public class MemberMain {

    public static void main(String[] args) {
        int port = 5701;
        String members = "127.0.0.1:5701,127.0.0.1:5702,127.0.0.1:5703";

        for (int i = 0; i < args.length; i++) {
            if ("--port".equals(args[i]) && i + 1 < args.length) {
                port = Integer.parseInt(args[++i]);
            } else if ("--members".equals(args[i]) && i + 1 < args.length) {
                members = args[++i];
            }
        }

        Config config = new Config();
        config.setClusterName("mm-cluster");

        // Network
        config.getNetworkConfig().setPort(port);
        config.getNetworkConfig().setPortAutoIncrement(false);

        JoinConfig join = config.getNetworkConfig().getJoin();
        join.getMulticastConfig().setEnabled(false);
        join.getTcpIpConfig().setEnabled(true);

        Arrays.stream(members.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .forEach(m -> join.getTcpIpConfig().addMember(m));

        Hazelcast.newHazelcastInstance(config);
        System.out.println("Hazelcast member started on port " + port);
    }
}
