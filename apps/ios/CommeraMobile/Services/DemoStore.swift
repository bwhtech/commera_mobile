#if DEBUG
import CommeraCore

struct DemoStore {
    let account = StoreAccount(
        siteOrigin: "https://demo.example.com",
        storeName: "Morrow Home",
        hostDisplay: "demo.example.com",
        clientID: "demo",
        currencyCode: "USD",
        locationName: "Portland",
        authMode: .oauthPKCE
    )
    let orders = DemoOrdersRepository()
    let catalog = DemoCatalogRepository()
    let metrics = DemoMetricsRepository()
}
#endif
