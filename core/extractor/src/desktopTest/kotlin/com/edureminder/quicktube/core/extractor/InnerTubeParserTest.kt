package com.edureminder.quicktube.core.extractor

import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InnerTubeParserTest {
    private val client = YouTubeInnerTubeClient(OkHttpClient())

    @Test
    fun extractsCookiesAndComputesDeterministicSapisidHash() {
        val cookie = "PREF=tz=Asia.Kolkata; SAPISID=test_sapisid_value; __Secure-3PAPISID=backup_val"
        assertTrue(YouTubeInnerTubeClient.hasAuthCookies(cookie))
        assertEquals("test_sapisid_value", YouTubeInnerTubeClient.extractCookieValue(cookie, "SAPISID", "__Secure-3PAPISID"))
        assertFalse(YouTubeInnerTubeClient.hasAuthCookies("PREF=tz=UTC; VISITOR_INFO1_LIVE=abc"))

        val auth = YouTubeInnerTubeClient.computeSapisidHash("test_sapisid_value", "https://www.youtube.com", 1_700_000_000L)
        // "SAPISIDHASH " (12) + "1700000000" (10) + "_" (1) + SHA-1 hex (40) = 63 chars
        assertTrue(auth.matches(Regex("^SAPISIDHASH 1700000000_[0-9a-f]{40}$")))
        assertEquals(63, auth.length)
        assertEquals(auth, YouTubeInnerTubeClient.computeSapisidHash("test_sapisid_value", "https://www.youtube.com", 1_700_000_000L))
    }

    @Test
    fun parsesWebConfigFromHtmlYtcfg() {
        val html = """
            <script>ytcfg.set({"INNERTUBE_API_KEY":"demo_innertube_key_only","INNERTUBE_CLIENT_VERSION":"2.20261201.00.00","VISITOR_DATA":"Cgt123"});</script>
        """.trimIndent()
        val cfg = YouTubeInnerTubeClient.parseWebConfig(html)
        assertNotNull(cfg)
        assertEquals("demo_innertube_key_only", cfg!!.apiKey)
        assertEquals("2.20261201.00.00", cfg.clientVersion)
        assertEquals("Cgt123", cfg.visitorData)
        assertNull(YouTubeInnerTubeClient.parseWebConfig("<html>no config</html>"))
    }

    @Test
    fun parsesAccountProfileFromAccountMenuJson() {
        val json = """
            {
              "actions": [
                {
                  "openPopupAction": {
                    "popup": {
                      "multiPageMenuRenderer": {
                        "header": {
                          "activeAccountHeaderRenderer": {
                            "accountName": { "simpleText": "Shavan Studio" },
                            "channelHandle": { "runs": [ { "text": "@shavan_dev" } ] },
                            "accountPhoto": { "thumbnails": [ { "url": "//yt3.ggpht.com/avatar48.jpg" }, { "url": "//yt3.ggpht.com/avatar88.jpg" } ] }
                          }
                        }
                      }
                    }
                  }
                }
              ]
            }
        """.trimIndent()

        val profile = client.parseAccountMenuJson(json)
        assertNotNull(profile)
        assertEquals("Shavan Studio", profile!!.name)
        assertEquals("@shavan_dev", profile.handle)
        assertEquals("https://yt3.ggpht.com/avatar88.jpg", profile.avatarUrl)
    }

    @Test
    fun parsesClassicAndModernLockupVideosWithChipsAndContinuation() {
        val json = """
            {
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "content": {
                          "richGridRenderer": {
                            "header": {
                              "feedFilterChipBarRenderer": {
                                "contents": [
                                  {
                                    "chipCloudChipRenderer": {
                                      "text": { "simpleText": "All" },
                                      "isSelected": true
                                    }
                                  },
                                  {
                                    "chipCloudChipRenderer": {
                                      "text": { "runs": [ { "text": "Android Dev" } ] },
                                      "isSelected": false,
                                      "navigationEndpoint": { "continuationCommand": { "token": "CHIP_TOKEN_ANDROID" } }
                                    }
                                  },
                                  {
                                    "chipCloudChipRenderer": {
                                      "text": { "simpleText": "Shorts" }
                                    }
                                  }
                                ]
                              }
                            },
                            "contents": [
                              {
                                "richItemRenderer": {
                                  "content": {
                                    "videoRenderer": {
                                      "videoId": "vidClassic01",
                                      "title": { "runs": [ { "text": "Kotlin Coroutines Deep Dive" } ] },
                                      "thumbnail": { "thumbnails": [ { "url": "http://i.ytimg.com/vi/vidClassic01/hqdefault.jpg" } ] },
                                      "ownerText": { "runs": [ { "text": "Kotlin Official", "navigationEndpoint": { "browseEndpoint": { "browseId": "UC123456" } } } ] },
                                      "lengthText": { "simpleText": "14:20" },
                                      "shortViewCountText": { "simpleText": "125K views" },
                                      "publishedTimeText": { "simpleText": "3 days ago" }
                                    }
                                  }
                                }
                              },
                              {
                                "richItemRenderer": {
                                  "content": {
                                    "lockupViewModel": {
                                      "contentId": "vidLockup02",
                                      "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                                      "rendererContext": {
                                        "commandContext": {
                                          "onTap": {
                                            "innertubeCommand": {
                                              "commandMetadata": { "webCommandMetadata": { "url": "/watch?v=vidLockup02" } },
                                              "watchEndpoint": { "videoId": "vidLockup02" }
                                            }
                                          }
                                        }
                                      },
                                      "contentImage": {
                                        "thumbnailViewModel": {
                                          "image": { "sources": [ { "url": "https://i.ytimg.com/vi/vidLockup02/maxres.jpg" } ] },
                                          "overlays": [
                                            {
                                              "thumbnailOverlayBadgeViewModel": {
                                                "thumbnailBadges": [
                                                  { "thumbnailBadgeViewModel": { "text": "1:02:05", "badgeStyle": "THUMBNAIL_OVERLAY_BADGE_STYLE_DEFAULT" } }
                                                ]
                                              }
                                            }
                                          ]
                                        }
                                      },
                                      "metadata": {
                                        "lockupMetadataViewModel": {
                                          "title": { "content": "Liquid Glass Compose Masterclass" },
                                          "image": {
                                            "decoratedAvatarViewModel": {
                                              "avatar": { "avatarViewModel": { "image": { "sources": [ { "url": "//yt3.ggpht.com/ch2.jpg" } ] } } },
                                              "rendererContext": {
                                                "commandContext": {
                                                  "onTap": { "innertubeCommand": { "browseEndpoint": { "browseId": "UC999888" } } }
                                                }
                                              }
                                            }
                                          },
                                          "metadata": {
                                            "contentMetadataViewModel": {
                                              "metadataRows": [
                                                { "metadataParts": [ { "text": { "content": "Compose Lab" } } ] },
                                                { "metadataParts": [ { "text": { "content": "1.5M views" } }, { "text": { "content": "1 week ago" } } ] }
                                              ]
                                            }
                                          }
                                        }
                                      }
                                    }
                                  }
                                }
                              },
                              {
                                "continuationItemRenderer": {
                                  "continuationEndpoint": {
                                    "continuationCommand": { "token": "NEXT_PAGE_TOKEN" }
                                  }
                                }
                              }
                            ]
                          }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val page = client.parseBrowseJson(json)
        assertEquals(2, page.chips.size)
        assertEquals("All", page.chips[0].label)
        assertTrue(page.chips[0].selected)
        assertEquals("CHIP_TOKEN_ANDROID", page.chips[1].continuationToken)

        assertEquals(2, page.items.size)
        val first = page.items[0]
        assertEquals("https://www.youtube.com/watch?v=vidClassic01", first.url)
        assertEquals("Kotlin Coroutines Deep Dive", first.title)
        assertEquals("Kotlin Official", first.uploader)
        assertEquals("https://www.youtube.com/channel/UC123456", first.uploaderUrl)
        assertEquals(860L, first.durationSec)
        assertEquals(125_000L, first.viewCount)
        assertEquals("https://i.ytimg.com/vi/vidClassic01/hqdefault.jpg", first.thumbnail)

        val second = page.items[1]
        assertEquals("https://www.youtube.com/watch?v=vidLockup02", second.url)
        assertEquals("Liquid Glass Compose Masterclass", second.title)
        assertEquals("Compose Lab", second.uploader)
        assertEquals("https://www.youtube.com/channel/UC999888", second.uploaderUrl)
        assertEquals("https://yt3.ggpht.com/ch2.jpg", second.uploaderAvatar)
        assertEquals(3725L, second.durationSec)
        assertEquals(1_500_000L, second.viewCount)
        assertEquals("1 week ago", second.uploadDate)

        assertEquals("NEXT_PAGE_TOKEN", page.continuationToken)
        assertFalse(page.requiresReauth)
    }

    @Test
    fun parsesSubscribedChannels() {
        val json = """
            {
              "items": [
                {
                  "channelRenderer": {
                    "channelId": "UCabc123",
                    "title": { "simpleText": "Tech Channel" },
                    "thumbnail": { "thumbnails": [ { "url": "//yt3.ggpht.com/tech.jpg" } ] }
                  }
                }
              ]
            }
        """.trimIndent()
        val channels = client.parseSubscribedChannelsJson(json)
        assertEquals(1, channels.size)
        assertEquals("https://www.youtube.com/channel/UCabc123", channels[0].url)
        assertEquals("Tech Channel", channels[0].name)
        assertEquals("https://yt3.ggpht.com/tech.jpg", channels[0].avatar)
    }
}
