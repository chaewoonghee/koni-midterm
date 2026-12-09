package com.koni.core

import org.junit.Assert.*
import org.junit.Test
import java.net.URLDecoder

class MapLinkRulesTest {
    private val origin = GeoPoint(37.5665, 126.978, 18.0, 100L)
    private val destination = NearbyPlace("123", "약국 & 은행", "서울 중구", "", 37.57, 126.98, 400.0)

    @Test fun `google route carries the selected mode and exact coordinates`() {
        val link = MapLinkRules.googleDirections(origin, destination, TravelMode.TRANSIT)
        assertTrue(link.startsWith("https://www.google.com/maps/dir/?"))
        assertTrue(link.contains("travelmode=transit"))
        assertTrue(link.contains("37.57%2C126.98"))
        assertTrue(link.contains("37.5665%2C126.978"))
    }

    @Test fun `kakao and naver routes safely preserve Korean and punctuation`() {
        val kakao = MapLinkRules.kakaoDirections(origin, destination, TravelMode.CAR)
        assertTrue(kakao.startsWith("https://map.kakao.com/link/by/car/"))
        assertTrue(kakao.contains("%26"))
        assertTrue(MapLinkRules.kakaoDirections(origin, destination, TravelMode.TRANSIT).contains("/link/by/traffic/"))
        assertTrue(MapLinkRules.kakaoDirections(origin, destination, TravelMode.WALK).contains("/link/by/walk/"))
        val naver = MapLinkRules.naverAppDirections("com.koni.app", origin, destination, TravelMode.WALK)
        assertTrue(naver.startsWith("nmap://route/walk?"))
        assertTrue(URLDecoder.decode(naver.substringAfter("dname="), Charsets.UTF_8.name()).startsWith("약국 & 은행"))
        assertTrue(MapLinkRules.naverWebSearchFallback(destination).contains("%26"))
    }

    @Test fun `tmap proxy route only exposes encoded destination without provider credentials`() {
        val link = MapLinkRules.tmapProxyRoute("https://maps.example", destination)
        assertTrue(link.startsWith("https://maps.example/maps/tmap?kind=route"))
        assertTrue(link.contains("%26"))
        assertFalse(link.contains("appKey"))
    }
}
