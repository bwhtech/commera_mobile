import CommeraCore

struct DemoStore {
    let account = StoreAccount(
        siteOrigin: "https://demo.example.com",
        storeName: "Morrow Home",
        hostDisplay: "demo.example.com",
        clientID: "demo",
        currencyCode: "USD",
        locationName: "Portland",
        isDemo: true
    )
    let orders = DemoOrdersRepository()
    let catalog = DemoCatalogRepository()
    let metrics = DemoMetricsRepository()
}
