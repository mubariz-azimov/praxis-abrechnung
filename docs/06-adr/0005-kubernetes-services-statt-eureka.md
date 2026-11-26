# ADR-0005: Kubernetes Services statt Eureka

## Kontext
Services müssen einander finden und Last verteilen. Spring Cloud bietet dafür Eureka und einen clientseitigen Load Balancer.

## Entscheidung
Kein Eureka, kein clientseitiger Load Balancer. In Kubernetes löst ein `Service` per DNS (`claim-service:8083`) auf und verteilt per kube-proxy auf alle bereiten Pods. In Docker Compose übernimmt der Container-Name die Rolle des DNS-Namens. Service-URLs sind Konfiguration (`@ConfigurationProperties`).

## Konsequenzen
- Weniger Infrastruktur und weniger Code; die Plattform übernimmt Discovery, Health-basiertes Routing (Readiness-Probe) und Load Balancing.
- Load Balancing ist verbindungsbasiert (L4). Für HTTP/1.1 mit Keep-Alive ist das in der Praxis ausreichend.
- Kein Discovery außerhalb von Kubernetes/Compose; für die Demo nicht nötig.

## Alternativen
- **Eureka + Spring Cloud LoadBalancer:** sinnvoll ohne Plattform (VMs), doppelt in Kubernetes.
- **Service Mesh (Istio/Linkerd):** L7-Balancing, mTLS, Retries; für die Demo zu schwer (siehe 09).
