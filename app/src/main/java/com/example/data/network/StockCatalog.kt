package com.example.data.network

import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockSearchResult
import java.util.Locale

/**
 * Built-in offline catalog of ~120 popular BIST stocks and ~60 popular US/Global stocks & ETFs
 * for instant zero-latency autocomplete even offline, complemented by live Yahoo Finance search.
 */
object StockCatalog {

    private fun bist(code: String, name: String): StockSearchResult = StockSearchResult(
        symbol = "${code.uppercase(Locale.US)}.IS",
        displayCode = code.uppercase(Locale.US),
        companyName = name,
        market = StockMarket.BIST,
        currency = StockCurrency.TRY,
        exchangeLabel = "BIST",
        isFromLocalCatalog = true,
    )

    private fun us(code: String, name: String, exchange: String = "NASDAQ"): StockSearchResult = StockSearchResult(
        symbol = code.uppercase(Locale.US),
        displayCode = code.uppercase(Locale.US),
        companyName = name,
        market = StockMarket.US,
        currency = StockCurrency.USD,
        exchangeLabel = exchange,
        isFromLocalCatalog = true,
    )

    private fun globalEur(symbol: String, code: String, name: String, exchange: String): StockSearchResult =
        StockSearchResult(
            symbol = symbol.uppercase(Locale.US),
            displayCode = code.uppercase(Locale.US),
            companyName = name,
            market = StockMarket.GLOBAL,
            currency = StockCurrency.EUR,
            exchangeLabel = exchange,
            isFromLocalCatalog = true,
        )

    val POPULAR_BIST: List<StockSearchResult> = listOf(
        bist("THYAO", "Türk Hava Yolları"),
        bist("ASELS", "Aselsan Elektronik"),
        bist("TUPRS", "Tüpraş"),
        bist("EREGL", "Ereğli Demir ve Çelik"),
        bist("FROTO", "Ford Otosan"),
        bist("BIMAS", "BİM Birleşik Mağazalar"),
        bist("AKBNK", "Akbank"),
        bist("GARAN", "Garanti BBVA"),
        bist("ISCTR", "Türkiye İş Bankası (C)"),
        bist("YKBNK", "Yapı ve Kredi Bankası"),
        bist("KCHOL", "Koç Holding"),
        bist("SAHOL", "Sabancı Holding"),
        bist("SISE", "Şişecam"),
        bist("TCELL", "Turkcell İletişim"),
        bist("TTKOM", "Türk Telekom"),
        bist("TOASO", "Tofaş Oto Fabrikaları"),
        bist("PGSUS", "Pegasus Hava Taşımacılığı"),
        bist("TAVHL", "TAV Havalimanları"),
        bist("MGROS", "Migros Ticaret"),
        bist("DOAS", "Doğuş Otomotiv"),
        bist("ENJSA", "Enerjisa Enerji"),
        bist("CCOLA", "Coca-Cola İçecek"),
        bist("AEFES", "Anadolu Efes"),
        bist("ARCLK", "Arçelik"),
        bist("VESTL", "Vestel Elektronik"),
        bist("VESBE", "Vestel Beyaz Eşya"),
        bist("PETKM", "Petkim Petrokimya"),
        bist("SASA", "SASA Polyester"),
        bist("HEKTS", "Hektaş Ticaret"),
        bist("GUBRF", "Gübre Fabrikaları"),
        bist("KOZAL", "Koza Altın İşletmeleri"),
        bist("KOZAA", "Koza Anadolu Metal"),
        bist("IPEKE", "İpek Doğal Enerji"),
        bist("KRDMD", "Kardemir (D)"),
        bist("ISDMR", "İskenderun Demir Çelik"),
        bist("EKGYO", "Emlak Konut GYO"),
        bist("ENKAI", "Enka İnşaat"),
        bist("ASTOR", "Astor Enerji"),
        bist("KONTR", "Kontrolmatik Teknoloji"),
        bist("GESAN", "Girişim Elektrik"),
        bist("EUPWR", "Europower Enerji"),
        bist("SMRTG", "Smart Güneş Enerjisi"),
        bist("CWENE", "CW Enerji"),
        bist("ALFAS", "Alfa Solar Enerji"),
        bist("MIATK", "MIA Teknoloji"),
        bist("PASEU", "Pasifik Eurasia Lojistik"),
        bist("FORTE", "Forte Bilgi İletişim"),
        bist("REEDR", "Reeder Teknoloji"),
        bist("SDTTR", "SDT Uzay ve Savunma"),
        bist("ALTNY", "Altınay Savunma"),
        bist("OTKAR", "Otokar"),
        bist("TTRAK", "Türk Traktör"),
        bist("BRISA", "Brisa Bridgestone"),
        bist("GOODY", "Goodyear Lastikleri"),
        bist("AKSA", "Aksa Akrilik Kimya"),
        bist("AKSEN", "Aksa Enerji"),
        bist("ALARK", "Alarko Holding"),
        bist("DOHOL", "Doğan Holding"),
        bist("AGHOL", "AG Anadolu Grubu Holding"),
        bist("TKFEN", "Tekfen Holding"),
        bist("BERA", "Bera Holding"),
        bist("HALKB", "Türkiye Halk Bankası"),
        bist("VAKBN", "Türkiye Vakıflar Bankası"),
        bist("TSKB", "TSKB"),
        bist("SKBNK", "Şekerbank"),
        bist("ALBRK", "Albaraka Türk"),
        bist("ISMEN", "İş Yatırım Menkul Değerler"),
        bist("ISGYO", "İş GYO"),
        bist("TORGYO", "Torunlar GYO"),
        bist("TRGYO", "Torunlar GYO"),
        bist("SNGYO", "Sinpaş GYO"),
        bist("OYAKC", "Oyak Çimento"),
        bist("CIMSA", "Çimsa Çimento"),
        bist("AKCNS", "Akçansa Çimento"),
        bist("NUHCM", "Nuh Çimento"),
        bist("BUCIM", "Bursa Çimento"),
        bist("ULKER", "Ülker Bisküvi"),
        bist("SOKM", "Şok Marketler"),
        bist("MAVI", "Mavi Giyim"),
        bist("LCW", "LC Waikiki"),
        bist("VAKKO", "Vakko Tekstil"),
        bist("YATAS", "Yataş Yatak"),
        bist("KORDS", "Kordsa Teknik Tekstil"),
        bist("EGEEN", "Ege Endüstri"),
        bist("JANTS", "Jantsa Jant Sanayi"),
        bist("PARSN", "Parsan Makina"),
        bist("TMSN", "Tümosan Motor"),
        bist("KARSN", "Karsan Otomotiv"),
        bist("ASUZU", "Anadolu Isuzu"),
        bist("LOGO", "Logo Yazılım"),
        bist("ARDYZ", "ARD Grup Bilişim"),
        bist("KFEIN", "Kafein Yazılım"),
        bist("SMART", "Smartiks Yazılım"),
        bist("INDES", "İndeks Bilgisayar"),
        bist("ARENA", "Arena Bilgisayar"),
        bist("NETAS", "Netaş Telekomünikasyon"),
        bist("KAREL", "Karel Elektronik"),
        bist("MPARK", "MLP Sağlık (Medical Park)"),
        bist("LKMNH", "Lokman Hekim Sağlık"),
        bist("SELEC", "Selçuk Ecza Deposu"),
        bist("DEVA", "Deva Holding"),
        bist("ECILC", "EİS Eczacıbaşı İlaç"),
        bist("ECZYT", "Eczacıbaşı Yatırım"),
        bist("TURSG", "Türkiye Sigorta"),
        bist("ANSGR", "Anadolu Sigorta"),
        bist("AGESA", "AgeSA Hayat ve Emeklilik"),
        bist("ANHYT", "Anadolu Hayat Emeklilik"),
        bist("AKGRT", "Aksigorta"),
        bist("ZOREN", "Zorlu Enerji"),
        bist("ODAS", "Odaş Elektrik"),
        bist("CANTE", "Çan2 Termik"),
        bist("GWIND", "Galata Wind Enerji"),
        bist("AYDEM", "Aydem Yenilenebilir Enerji"),
        bist("BIOEN", "Biotrend Çevre ve Enerji"),
        bist("MAGEN", "Margün Enerji"),
        bist("KCAER", "Kocaer Çelik"),
        bist("YEOTK", "YEO Teknoloji"),
        bist("KAYSE", "Kayseri Şeker"),
        bist("TUKAS", "Tukaş Gıda"),
        bist("TATGD", "Tat Gıda"),
        bist("PNSUT", "Pınar Süt"),
        bist("TABGD", "TAB Gıda"),
    )

    val POPULAR_FOREIGN: List<StockSearchResult> = listOf(
        us("AAPL", "Apple Inc.", "NASDAQ"),
        us("MSFT", "Microsoft Corporation", "NASDAQ"),
        us("NVDA", "NVIDIA Corporation", "NASDAQ"),
        us("AMZN", "Amazon.com, Inc.", "NASDAQ"),
        us("GOOGL", "Alphabet Inc. (Class A)", "NASDAQ"),
        us("GOOG", "Alphabet Inc. (Class C)", "NASDAQ"),
        us("META", "Meta Platforms, Inc.", "NASDAQ"),
        us("TSLA", "Tesla, Inc.", "NASDAQ"),
        us("BRK-B", "Berkshire Hathaway Inc.", "NYSE"),
        us("AVGO", "Broadcom Inc.", "NASDAQ"),
        us("JPM", "JPMorgan Chase & Co.", "NYSE"),
        us("V", "Visa Inc.", "NYSE"),
        us("MA", "Mastercard Incorporated", "NYSE"),
        us("WMT", "Walmart Inc.", "NYSE"),
        us("COST", "Costco Wholesale Corp.", "NASDAQ"),
        us("NFLX", "Netflix, Inc.", "NASDAQ"),
        us("AMD", "Advanced Micro Devices", "NASDAQ"),
        us("INTC", "Intel Corporation", "NASDAQ"),
        us("ORCL", "Oracle Corporation", "NYSE"),
        us("CRM", "Salesforce, Inc.", "NYSE"),
        us("ADBE", "Adobe Inc.", "NASDAQ"),
        us("PLTR", "Palantir Technologies", "NASDAQ"),
        us("UBER", "Uber Technologies, Inc.", "NYSE"),
        us("SPOT", "Spotify Technology", "NYSE"),
        us("SHOP", "Shopify Inc.", "NYSE"),
        us("KO", "The Coca-Cola Company", "NYSE"),
        us("PEP", "PepsiCo, Inc.", "NASDAQ"),
        us("MCD", "McDonald's Corporation", "NYSE"),
        us("SBUX", "Starbucks Corporation", "NASDAQ"),
        us("NKE", "NIKE, Inc.", "NYSE"),
        us("DIS", "The Walt Disney Company", "NYSE"),
        us("JNJ", "Johnson & Johnson", "NYSE"),
        us("PG", "Procter & Gamble Co.", "NYSE"),
        us("LLY", "Eli Lilly and Company", "NYSE"),
        us("UNH", "UnitedHealth Group", "NYSE"),
        us("PFE", "Pfizer Inc.", "NYSE"),
        us("XOM", "Exxon Mobil Corporation", "NYSE"),
        us("CVX", "Chevron Corporation", "NYSE"),
        us("BA", "The Boeing Company", "NYSE"),
        us("CAT", "Caterpillar Inc.", "NYSE"),
        us("O", "Realty Income Corporation", "NYSE"),
        us("T", "AT&T Inc.", "NYSE"),
        us("VZ", "Verizon Communications", "NYSE"),
        us("BAC", "Bank of America Corp.", "NYSE"),
        us("GS", "Goldman Sachs Group", "NYSE"),
        us("PYPL", "PayPal Holdings, Inc.", "NASDAQ"),
        us("SQ", "Block, Inc.", "NYSE"),
        us("COIN", "Coinbase Global, Inc.", "NASDAQ"),
        us("TSM", "Taiwan Semiconductor (TSMC)", "NYSE"),
        us("ASML", "ASML Holding N.V.", "NASDAQ"),
        us("NVO", "Novo Nordisk A/S", "NYSE"),
        us("BABA", "Alibaba Group Holding", "NYSE"),
        us("VOO", "Vanguard S&P 500 ETF", "NYSE Arca"),
        us("SPY", "SPDR S&P 500 ETF Trust", "NYSE Arca"),
        us("QQQ", "Invesco QQQ Trust (Nasdaq-100)", "NASDAQ"),
        us("QQQM", "Invesco NASDAQ 100 ETF", "NASDAQ"),
        us("VTI", "Vanguard Total Stock Market ETF", "NYSE Arca"),
        us("SCHD", "Schwab U.S. Dividend Equity ETF", "NYSE Arca"),
        us("VYM", "Vanguard High Dividend Yield ETF", "NYSE Arca"),
        us("VT", "Vanguard Total World Stock ETF", "NYSE Arca"),
        globalEur("VWCE.DE", "VWCE", "Vanguard FTSE All-World UCITS ETF", "XETRA"),
        globalEur("IWDA.AS", "IWDA", "iShares Core MSCI World UCITS ETF", "Euronext"),
        globalEur("SAP.DE", "SAP", "SAP SE", "XETRA"),
        globalEur("SIE.DE", "SIE", "Siemens AG", "XETRA"),
    )

    val ALL_ITEMS: List<StockSearchResult> = (POPULAR_BIST + POPULAR_FOREIGN)
        .distinctBy { it.symbol }

    fun searchLocal(query: String, limit: Int = 20): List<StockSearchResult> {
        val clean = normalizeTurkish(query)
        if (clean.isBlank()) return (POPULAR_BIST.take(10) + POPULAR_FOREIGN.take(6)).take(limit)
        val cleanWithoutIs = clean.removeSuffix(".is")

        return ALL_ITEMS
            .mapNotNull { item ->
                val code = item.displayCode.lowercase(Locale.US)
                val sym = item.symbol.lowercase(Locale.US)
                val name = normalizeTurkish(item.companyName)
                val score = when {
                    code == cleanWithoutIs || sym == clean -> 0
                    code.startsWith(cleanWithoutIs) -> if (item.market == StockMarket.BIST) 1 else 2
                    name.startsWith(clean) -> 3
                    code.contains(cleanWithoutIs) -> 4
                    name.contains(clean) -> 5
                    else -> return@mapNotNull null
                }
                score to item
            }
            .sortedWith(compareBy<Pair<Int, StockSearchResult>> { it.first }.thenBy { it.second.displayCode })
            .map { it.second }
            .take(limit)
    }

    private fun normalizeTurkish(raw: String): String = raw
        .trim()
        .lowercase(Locale.forLanguageTag("tr-TR"))
        .replace('ı', 'i')
        .replace('İ', 'i')
        .replace('ğ', 'g')
        .replace('ü', 'u')
        .replace('ş', 's')
        .replace('ö', 'o')
        .replace('ç', 'c')
}
