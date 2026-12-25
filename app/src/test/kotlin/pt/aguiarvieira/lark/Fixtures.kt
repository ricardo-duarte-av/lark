package pt.aguiarvieira.lark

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
          "replies": {"threads": [{"tweets": [{"id": "30", "text": []}], "hasMore": true}],
                      "related": [], "cursor": "CUR"}
        }
    """.trimIndent()
}
