import CommeraCore
import Testing

struct StoreCurrencyFormatTests {
    @Test(arguments: [
        ("USD", "$128,420.00"),
        ("INR", "₹1,28,420.00"),
        ("GBP", "£128,420.00"),
        ("EUR", "128.420,00\u{a0}€"),
    ])
    func followsStoreCurrency(code: String, expected: String) {
        #expect(128_420.0.formatted(.storeCurrency(code)) == expected)
    }
}
