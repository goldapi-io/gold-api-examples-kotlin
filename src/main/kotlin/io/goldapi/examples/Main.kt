package io.goldapi.examples

import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration

data class GoldApiResponse(
    val rawJson: String,
    val timestamp: Long,
    val metal: String,
    val currency: String,
    val exchange: String,
    val symbol: String,
    val previousClosePrice: Double,
    val openPrice: Double,
    val lowPrice: Double,
    val highPrice: Double,
    val openTime: Long,
    val price: Double,
    val change: Double,
    val changePercent: Double,
    val ask: Double,
    val bid: Double,
    val priceGram24k: Double,
    val priceGram22k: Double,
    val priceGram21k: Double,
    val priceGram20k: Double,
    val priceGram18k: Double,
    val priceGram16k: Double,
    val priceGram14k: Double,
    val priceGram10k: Double,
)

class GoldApiException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

fun fetchGoldPrice(
    token: String,
    metalSymbol: String,
    currencySymbol: String,
    client: HttpClient = HttpClient.newHttpClient(),
): GoldApiResponse {
    val endpoint = URI.create(
        "https://www.goldapi.io/api/${escapePath(metalSymbol)}/${escapePath(currencySymbol)}"
    )
    val request = HttpRequest.newBuilder(endpoint)
        .timeout(Duration.ofSeconds(30))
        .header("x-access-token", token)
        .header("Accept", "application/json")
        .GET()
        .build()

    val response = try {
        client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
    } catch (error: IOException) {
        throw GoldApiException("GoldAPI.io request failed: ${error.message}", error)
    } catch (error: InterruptedException) {
        Thread.currentThread().interrupt()
        throw GoldApiException("GoldAPI.io request interrupted.", error)
    }

    val body = response.body()

    if (response.statusCode() !in 200..299) {
        val message = jsonString(body, "error") ?: jsonString(body, "message") ?: response.statusCode().toString()
        throw GoldApiException("GoldAPI.io request failed (${response.statusCode()}): $message")
    }

    if (body.isBlank()) {
        throw GoldApiException("GoldAPI.io returned an empty or invalid JSON response.")
    }

    return GoldApiResponse(
        rawJson = body,
        timestamp = requiredJsonLong(body, "timestamp"),
        metal = requiredJsonString(body, "metal"),
        currency = requiredJsonString(body, "currency"),
        exchange = requiredJsonString(body, "exchange"),
        symbol = requiredJsonString(body, "symbol"),
        previousClosePrice = requiredJsonDouble(body, "prev_close_price"),
        openPrice = requiredJsonDouble(body, "open_price"),
        lowPrice = requiredJsonDouble(body, "low_price"),
        highPrice = requiredJsonDouble(body, "high_price"),
        openTime = requiredJsonLong(body, "open_time"),
        price = requiredJsonDouble(body, "price"),
        change = requiredJsonDouble(body, "ch"),
        changePercent = requiredJsonDouble(body, "chp"),
        ask = requiredJsonDouble(body, "ask"),
        bid = requiredJsonDouble(body, "bid"),
        priceGram24k = requiredJsonDouble(body, "price_gram_24k"),
        priceGram22k = requiredJsonDouble(body, "price_gram_22k"),
        priceGram21k = requiredJsonDouble(body, "price_gram_21k"),
        priceGram20k = requiredJsonDouble(body, "price_gram_20k"),
        priceGram18k = requiredJsonDouble(body, "price_gram_18k"),
        priceGram16k = requiredJsonDouble(body, "price_gram_16k"),
        priceGram14k = requiredJsonDouble(body, "price_gram_14k"),
        priceGram10k = requiredJsonDouble(body, "price_gram_10k"),
    )
}

fun printGoldPrice(data: GoldApiResponse) {
    println("GoldAPI.io ${data.metal}/${data.currency}")
    println("Price: ${data.price}")
    println("Bid: ${data.bid}")
    println("Ask: ${data.ask}")
    println("Change: ${data.change} (${data.changePercent}%)")
    println("Exchange: ${data.exchange}")
    println("Symbol: ${data.symbol}")
    println("\nFull response:")
    println(prettyPrintFlatJson(data.rawJson))
}

fun main(): Unit = kotlin.system.exitProcess(run())

fun run(): Int {
    val apiToken = System.getenv("GOLD_API_TOKEN")
    val metal = System.getenv("GOLD_API_METAL") ?: "XAU"
    val currency = System.getenv("GOLD_API_CURRENCY") ?: "USD"

    if (apiToken.isNullOrBlank()) {
        System.err.println("Missing GOLD_API_TOKEN environment variable.")
        System.err.println("Run: GOLD_API_TOKEN=your_token_here ./gradlew run")
        return 1
    }

    return try {
        val data = fetchGoldPrice(apiToken, metal, currency)
        printGoldPrice(data)
        0
    } catch (error: GoldApiException) {
        System.err.println(error.message)
        1
    }
}

private fun escapePath(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20")

private fun requiredJsonString(json: String, key: String): String =
    jsonString(json, key) ?: throw GoldApiException("GoldAPI.io response is missing '$key'.")

private fun requiredJsonDouble(json: String, key: String): Double =
    jsonNumber(json, key)?.toDoubleOrNull() ?: throw GoldApiException("GoldAPI.io response is missing '$key'.")

private fun requiredJsonLong(json: String, key: String): Long =
    jsonNumber(json, key)?.toLongOrNull() ?: throw GoldApiException("GoldAPI.io response is missing '$key'.")

private fun jsonString(json: String, key: String): String? {
    val pattern = Regex(""""${Regex.escape(key)}"\s*:\s*"((?:\\.|[^"\\])*)"""")
    return pattern.find(json)?.groupValues?.get(1)?.replace("\\\"", "\"")
}

private fun jsonNumber(json: String, key: String): String? {
    val pattern = Regex(""""${Regex.escape(key)}"\s*:\s*(-?\d+(?:\.\d+)?)""")
    return pattern.find(json)?.groupValues?.get(1)
}

private fun prettyPrintFlatJson(json: String): String =
    json.trim()
        .replace(Regex("""^\{\s*"""), "{\n  ")
        .replace(Regex("""\s*}\s*$"""), "\n}")
        .replace(Regex(""",\s*""""), ",\n  \"")
