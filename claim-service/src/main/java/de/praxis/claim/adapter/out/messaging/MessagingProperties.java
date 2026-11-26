package de.praxis.claim.adapter.out.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("claim.messaging")
record MessagingProperties(String claimDecidedTopic) {
}
