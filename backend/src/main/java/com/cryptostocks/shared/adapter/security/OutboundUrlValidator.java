package com.cryptostocks.shared.adapter.security;

import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Outbound URL & DNS-rebinding validator enforcing strict HTTPS allowlist and blocking
 * loopback, RFC1918, link-local/metadata, CGNAT, and IPv6 ULA address ranges.
 */
@Component
public class OutboundUrlValidator {

    @FunctionalInterface
    public interface DnsResolver {
        InetAddress[] resolveAll(String host) throws UnknownHostException;
    }

    private final Set<String> allowedHosts;
    private final DnsResolver dnsResolver;

    @Autowired
    public OutboundUrlValidator(
        @Value("${app.external.allowed-hosts:api.binance.com,api.coingecko.com,api.alternative.me,economia.awesomeapi.com.br,api.frankfurter.app,data.sec.gov,finnhub.io,query1.finance.yahoo.com,query2.finance.yahoo.com,api.stlouisfed.org,api.nasdaq.com,brapi.dev,www.b3.com.br,public.api.bsky.app,generativelanguage.googleapis.com,www.coindesk.com,cointelegraph.com,decrypt.co,search.cnbc.com,www.infomoney.com.br}")
        List<String> allowedHosts
    ) {
        this(allowedHosts, InetAddress::getAllByName);
    }

    public OutboundUrlValidator(List<String> allowedHosts, DnsResolver dnsResolver) {
        this.allowedHosts = allowedHosts.stream()
            .map(h -> h.trim().toLowerCase(Locale.ROOT))
            .filter(h -> !h.isEmpty())
            .collect(Collectors.toUnmodifiableSet());
        this.dnsResolver = dnsResolver;
    }

    /**
     * Validates an outbound HTTP fetch URI against scheme, host allowlist, and DNS resolution rules.
     */
    public void validateOutboundUri(URI uri) {
        if (uri == null) {
            throw ssrfBlocked("URI de destino ausente.");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !"https".equalsIgnoreCase(scheme)) {
            throw ssrfBlocked("Apenas conexões HTTPS são permitidas para integrações externas.");
        }
        if (uri.getRawUserInfo() != null) {
            throw ssrfBlocked("Credenciais embutidas na URL são proibidas.");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw ssrfBlocked("Host de destino inválido.");
        }
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        if (!allowedHosts.contains(normalizedHost)) {
            throw ssrfBlocked("Host não autorizado pela política de allowlist de saída.");
        }
        int port = uri.getPort();
        if (port != -1 && port != 443) {
            throw ssrfBlocked("Porta não permitida para integração externa HTTPS.");
        }
        validateResolvedAddresses(normalizedHost);
    }

    /**
     * Validates an external user-facing link (news article, social profile) without requiring
     * the publisher host to be in the server-side fetch allowlist, while blocking dangerous schemes
     * and private/internal targets.
     */
    public void validateExternalLink(String candidateUrl) {
        if (candidateUrl == null || candidateUrl.isBlank()) {
            throw invalidLink("Link externo ausente.");
        }
        if (candidateUrl.chars().anyMatch(c -> c <= 0x1F || c == 0x7F)) {
            throw invalidLink("Link externo contém caracteres de controle inválidos.");
        }
        URI uri;
        try {
            uri = URI.create(candidateUrl.trim());
        } catch (IllegalArgumentException ex) {
            throw invalidLink("Link externo malformado.");
        }
        if (uri.getScheme() == null || !"https".equalsIgnoreCase(uri.getScheme())) {
            throw invalidLink("Links externos devem utilizar estritamente o esquema https://.");
        }
        if (uri.getRawUserInfo() != null) {
            throw invalidLink("Links externos não podem conter credenciais.");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank() || !host.contains(".")) {
            throw invalidLink("Host de link externo inválido.");
        }
        String normalized = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(normalized) || normalized.endsWith(".local") || normalized.endsWith(".internal")) {
            throw invalidLink("Host interno proibido em link externo.");
        }
        if (isIpLiteral(normalized)) {
            try {
                InetAddress addr = InetAddress.getByName(normalized);
                if (isForbiddenAddress(addr)) {
                    throw invalidLink("Endereço IP privado ou reservado proibido em link externo.");
                }
            } catch (UnknownHostException ex) {
                throw invalidLink("Endereço IP inválido em link externo.");
            }
        }
    }

    private void validateResolvedAddresses(String host) {
        InetAddress[] addresses;
        try {
            addresses = dnsResolver.resolveAll(host);
        } catch (UnknownHostException ex) {
            throw ssrfBlocked("Falha ao resolver DNS do host externo autorizado.");
        }
        if (addresses == null || addresses.length == 0) {
            throw ssrfBlocked("Nenhum endereço IP retornado para o host externo.");
        }
        for (InetAddress address : addresses) {
            if (isForbiddenAddress(address)) {
                throw ssrfBlocked("Endereço IP interno/privado/metadata bloqueado contra SSRF/DNS-rebinding.");
            }
        }
    }

    public static boolean isForbiddenAddress(InetAddress address) {
        if (address == null) {
            return true;
        }
        if (address.isAnyLocalAddress()
            || address.isLoopbackAddress()
            || address.isLinkLocalAddress()
            || address.isSiteLocalAddress()
            || address.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        if (address instanceof Inet4Address && bytes.length == 4) {
            return isForbiddenIpv4(bytes);
        }
        if (address instanceof Inet6Address && bytes.length == 16) {
            int firstByte = bytes[0] & 0xFF;
            // IPv6 Unique Local Address fc00::/7
            if ((firstByte & 0xFE) == 0xFC) {
                return true;
            }
            // IPv6 Link-local fe80::/10
            int secondByte = bytes[1] & 0xFF;
            if (firstByte == 0xFE && (secondByte & 0xC0) == 0x80) {
                return true;
            }
            // IPv4-mapped IPv6 ::ffff:0:0/96
            boolean ipv4Mapped = true;
            for (int i = 0; i < 10; i++) {
                if (bytes[i] != 0) {
                    ipv4Mapped = false;
                    break;
                }
            }
            if (ipv4Mapped && (bytes[10] & 0xFF) == 0xFF && (bytes[11] & 0xFF) == 0xFF) {
                byte[] v4 = new byte[]{bytes[12], bytes[13], bytes[14], bytes[15]};
                return isForbiddenIpv4(v4);
            }
        }
        return false;
    }

    private static boolean isForbiddenIpv4(byte[] b) {
        int o1 = b[0] & 0xFF;
        int o2 = b[1] & 0xFF;
        // 0.0.0.0/8, 10.0.0.0/8, 127.0.0.0/8
        if (o1 == 0 || o1 == 10 || o1 == 127) {
            return true;
        }
        // 100.64.0.0/10 (CGNAT)
        if (o1 == 100 && (o2 >= 64 && o2 <= 127)) {
            return true;
        }
        // 169.254.0.0/16 (Link-local / cloud metadata 169.254.169.254)
        if (o1 == 169 && o2 == 254) {
            return true;
        }
        // 172.16.0.0/12 (RFC1918)
        if (o1 == 172 && (o2 >= 16 && o2 <= 31)) {
            return true;
        }
        // 192.168.0.0/16 (RFC1918)
        if (o1 == 192 && o2 == 168) {
            return true;
        }
        // 224.0.0.0/4 multicast + 240.0.0.0/4 reserved
        return o1 >= 224;
    }

    private boolean isIpLiteral(String host) {
        if (host.startsWith("[") && host.endsWith("]")) {
            return true;
        }
        return host.matches("^\\d{1,3}(\\.\\d{1,3}){3}$") || host.contains(":");
    }

    private PlatformException ssrfBlocked(String detail) {
        return new PlatformException(
            ErrorCode.BUSINESS_RULE_VIOLATION,
            403,
            "Destino Externo Bloqueado",
            detail
        );
    }

    private PlatformException invalidLink(String detail) {
        return new PlatformException(
            ErrorCode.VALIDATION_ERROR,
            400,
            "Link Externo Inválido",
            detail
        );
    }
}
