package pt.aguiarvieira.lark

@Suppress("MaxLineLength")
object Fixtures {
    val conversation = """
        {
          "tweet": {
            "id": "2136484613333627248", "available": true, "conversationId": "1", "createdAt": 1798212600,
            "author": {"id": "1", "username": "space", "name": "Space", "avatar": "/pic/a.jpg",
                       "verified": "government", "protected": false},
            "text": [{"type": "text", "text": "Hello "},
                     {"type": "mention", "text": "@someone", "username": "someone"},
                     {"type": "something new", "text": "!"}],
            "replyToId": null, "replyTo": [], "pinned": false, "hasThread": false, "location": null,
            "stats": {"replies": 1200, "retweets": 3, "likes": 4, "views": 5000000},
            "media": [{"type": "video", "available": true, "thumbnail": "/pic/t.jpg", "width": 1280, "height": 720,
                       "title": null, "durationMs": 65000, "hls": "/video/SIG/a.m3u8",
                       "mp4": [{"url": "/video/SIG/a.mp4", "bitrate": 2176000, "resolution": 720}]}],
            "mediaTags": [], "editIds": ["1"], "isAd": false, "isAI": false,
            "quote": {"id": "9", "available": false, "unavailableReason": "Deleted", "author": null}
          },
          "before": {"tweets": [], "hasMore": false},
          "after": {"tweets": [], "hasMore": false},
          "replies": {"threads": [{"tweets": [{"id": "30", "createdAt": 1798212700, "author": {"id": "2", "username": "someone", "name": "Someone"},
                       "text": [{"type": "text", "text": "A reply"}]}], "hasMore": true}],
                      "related": [], "cursor": "CUR"}
        }
    """.trimIndent()

    val timeline = """
        {
          "threads": [
            {"tweets": [{
              "id": "2136484613333627248", "createdAt": 1798212600,
              "author": {"id": "1", "username": "space", "name": "Space", "avatar": "/pic/a.jpg", "verified": "government"},
              "text": [{"type": "text", "text": "Hello "}, {"type": "mention", "text": "@someone", "username": "someone"},
                       {"type": "text", "text": "! We're launching at dawn, see you at the "},
                       {"type": "hashtag", "text": "#launch", "tag": "launch"}],
              "stats": {"replies": 1200, "retweets": 3400, "likes": 45000, "views": 5000000},
              "media": [{"type": "photo", "url": "/pic/1.jpg", "width": 1600, "height": 900, "alt": "A rocket"},
                        {"type": "photo", "url": "/pic/2.jpg", "width": 900, "height": 900},
                        {"type": "photo", "url": "/pic/3.jpg", "width": 900, "height": 900}]
            }, {
              "id": "31", "createdAt": 1798212900,
              "author": {"id": "1", "username": "space", "name": "Space", "avatar": "/pic/a.jpg", "verified": "government"},
              "text": [{"type": "text", "text": "Which one is your favorite?"}],
              "poll": {"options": [{"label": "Mars", "votes": 620}, {"label": "The Moon", "votes": 380}],
                       "votes": 1000, "leader": 0, "status": "Final results"}
            }]},
            {"tweets": [{
              "id": "32", "createdAt": 1798200000, "retweetId": "33", "retweetedAt": 1798210000,
              "retweetedBy": {"id": "1", "username": "space", "name": "Space"},
              "author": {"id": "2", "username": "someone", "name": "Someone", "avatar": "/pic/b.jpg", "verified": "blue"},
              "text": [{"type": "text", "text": "Read this"}],
              "card": {"kind": "summaryLarge", "url": "https://example.com", "title": "A story about space",
                       "description": "It is big.", "domain": "example.com", "image": "/pic/card.jpg"}
            }]}
          ],
          "cursor": null
        }
    """.trimIndent()

    val user = """
        {"user": {
          "id": "1", "username": "space", "name": "Space", "avatar": "/pic/a.jpg", "verified": "government",
          "banner": "/pic/banner.jpg", "bio": [{"type": "text", "text": "Exploring the universe"}],
          "location": "Earth", "website": "https://example.com/space", "joinedAt": 1230768000,
          "stats": {"tweets": 1000, "following": 170, "followers": 89000000, "likes": 5, "media": 900}
        }}
    """.trimIndent()
}
