/* Google Santa Tracker Speed Sketch, Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import kotlin.math.*

// Each pair of digits below is an (x,y) vertex on a 10×10 grid. Spaces lift the
// pen. These are our own examples, independent of Google's reference pictures.
// Several words include a second way to draw them with a four-way remote.
internal data class SketchPoint(val x: Float, val y: Float)
internal typealias SketchInk = List<List<SketchPoint>>

internal object SketchMatcher {
    private val prototypes = linkedMapOf(
        "holiday lights" to listOf("0124638491 232425363425 444546575544 737475868473",
            "0191 1113232111 4143535141 7173838171",
            "012343638391 23263523 43465543 63667563 83869583"),
        "stocking" to listOf("117175968879482411 1373","11515696991911 1353",
            "216166869788692821 2363","21818595692721 2383"),
        "chimney" to listOf("1272741412 24286864 2767 253565 3646 504132",
            "1383851513 25297975 224112 626052","2171792921 2373 2676 3536 6769"),
        "sleigh" to listOf("12257583663612 3638 6668 088897", "1216767212 2474 2628 6668 088896",
            "14258592871714 3739 7779 098998"),
        "ribbon" to listOf("4411164454818654 4429 5479","4401084454919854 4419 5489",
            "44030407344454818754 4519 5589"),
        "mistletoe" to listOf("493441702424 440301203344 5371846453 4557564545 3646473636 2838493828"),
        "mug" to listOf("12727667271612 738394968676","1171781811 728293968676",
            "1262681812 628393968666 315122 514161","1171771711 73939666"),
        "tree" to listOf("501333153508986585637350 48495958", "50188850 48495958",
            "40088840","4023331515088865637340 4849","304050537376969636161323233330 4649"),
        "snowflake" to listOf("4049 0494 1188 1881 204160 020426 284968 729476",
            "4059 0494 1089 1881","4059 1188 1881","4049 0494"),
        "candy cane" to listOf("181222627387891919","19212251718289797352322919",
            "141231617384896963423253342414","1421306072795963323414",
            "0311206071727959534233341403","04011171795953232404"),
        "ornament" to listOf("4324162839698786645343 4143535141 405131",
            "43251518396987856443 4043","2113151738688675612131 3040 1575"),
        "cookie" to listOf("3103151838597886937131 2324 6667 6364 2627 4445",
            "3112061939597986947131 2425 6566 5354 4748",
            "305072849688592917051230 3435 4647 6364"),
        "jetpack" to listOf("1217373212 5257777252 132333 536373 18192938 58596978",
            "1117474111 5157818151 172938 576978 153565"),
        "skier" to listOf("303251523230 325654 53274868 235476 262983 497998 1978",
            "302132514030 3355452778 335774 1977 470629"),
        "santa" to listOf("04143060849404 3373 1416284969888414 3435 6465 365767 8382",
            "14508414 243434 6465 1527194959897515 364667 9192",
            "140441609414 15172969878515 3435 6465 4555 374767"),
        "star" to listOf("40639376795829063440","5073946789582826033350",
            "408803942840","500895059850","408833138850","084088039308"),
        "snowman" to listOf("4032335362515040 34251618395978655434 363765 2343 4676",
            "4031325362515040 33242666545333 3617385969877636",
            "30505243323130 3324253666556433 361728395978877636 1343 5783",
            "3050523230 2326666323 1619898616","3050523230 2328787323",
            "3140516343332131 33151829597886634333"),
        "reindeer" to listOf("233758776423 231301 1302 738091 738092 3435 6465 4546565545",
            "341758887434 340201 1221 749192 8290 3536 6566 4748585747"),
        "nutcracker" to listOf("2171732321 2326565323 2628484646 56587876 242617 747687 3464 2528 6568",
            "2171732321 2325656323 2527777525 2729 7779 051725 756895"),
        "present" to listOf("1393981813 4448 1595 44213244 44617344",
            "0181880801 4148 0484","1191991911 5159 1494","0393980803 4458 45051585 23101443 43817143"),
        "campfire" to listOf("175978 1779 1977 17342344404163548467573717",
            "1779 1977 15324340555773763615","0789 0987 171354407717 37435637"),
        "penguin" to listOf("3114051828597886937231 230617 738795 25356568282725 3948 6958 34455534",
            "3050738788693927142330 230625 739676 3538686535 34456334"),
        "ice skater" to listOf("303243515230 424465 341583 45373618 457384 281907 8594"),
        "jingle bells" to listOf("172633415173867717 385968 414051 3738 1767",
            "17142331415163747817 38395968 31304151","1723727717 37385757 3032 6163"),
        "mittens" to listOf("1812215172768475877818 1777","28121231527375859583777828 2777",
            "2121616585872821 2767","18115155858818 1767"),
        "gingerbread man" to listOf("403132230305253729394658697978657595936352615040 4445 4647",
            "402132021435284956887654948273623140 4445 4647"),
        "wreath" to listOf("3012051739597886947130 33243556645333",
            "400516284978856240 43253658665343","0181880801 2363662623"),
        "candy" to listOf("233262837666362623 23021826 83929876","252336656573622523 25001725 75819375"),
        "elf" to listOf("154061839314 151829598864 152037 818762 3435 6465 374767",
            "04509404 14041507395988849474 3546 6574 4757"),
        "peppermint" to listOf("3012051839597896947130 4405 4430 4494 4459 4418 4478",
            "30130528395987847230 4133456567645141 4455582817"),
        "sweater" to listOf("214223042615386886747585735162514221 274767",
            "21415171939675686828282516050321 2767",
            "11322302061418187773869361514111","212363619395752878282415050321")
    )
    val words = prototypes.keys.toList()

    private const val GRID = 32
    private const val PAD = 2
    private const val SCALE = GRID - 1 - PAD * 2

    internal data class Guess(val word: String, val distance: Float)
    private data class Shape(val ink: IntArray, val distance: FloatArray)

    // Chamfer distance between both sets of ink pixels. The two directions
    // penalize missing lines as well as added ones. Drawing order is irrelevant.
    private fun shape(ink: SketchInk): Shape? {
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (line in ink) for (p in line) {
            minX = min(minX,p.x)
            minY = min(minY,p.y)
            maxX = max(maxX,p.x)
            maxY = max(maxY,p.y)
        }
        val span = max(maxX-minX,maxY-minY)
        if (span <= 0f || min(maxX-minX,maxY-minY) < span*.12f) return null
        val mask = FloatArray(GRID * GRID) { GRID.toFloat() }
        val sx = SCALE / (span*.6f+(maxX-minX)*.4f)
        val sy = SCALE / (span*.6f+(maxY-minY)*.4f)
        for (line in ink) {
            var a = 0f
            var b = 0f
            for ((i,p) in line.withIndex()) {
                val x = (p.x - (minX + maxX) / 2) * sx + (GRID - 1)*.5f
                val y = (p.y - (minY + maxY) / 2) * sy + (GRID - 1)*.5f
                if (i == 0) { a = x; b = y }
                val steps = max(1,ceil(max(abs(x-a),abs(y-b))).toInt())
                for (j in 0..steps) {
                    val px = (a + (x-a)*j/steps).roundToInt()
                    val py = (b + (y-b)*j/steps).roundToInt()
                    mask[py * GRID + px] = 0f
                }
                a = x
                b = y
            }
        }
        val occupied = mask.indices.filter { mask[it] == 0f }.toIntArray()
        if (occupied.size < 28) return null
        for (y in 1 until GRID) for (x in 1 until GRID-1) {
            val i = y * GRID + x
            mask[i] = min(mask[i], min(mask[i-1],mask[i-GRID])+1f)
            mask[i] = min(mask[i], min(mask[i-GRID-1],mask[i-GRID+1])+1.414f)
        }
        for (y in GRID-2 downTo 0) for (x in GRID-2 downTo 1) {
            val i = y * GRID + x
            mask[i] = min(mask[i], min(mask[i+1],mask[i+GRID])+1f)
            mask[i] = min(mask[i], min(mask[i+GRID-1],mask[i+GRID+1])+1.414f)
        }
        return Shape(occupied,mask)
    }

    private val examples by lazy {
        prototypes.mapValues { (_, variants) ->
            variants.map { variant ->
                val paths = variant.split(' ').map { line ->
                    line.chunked(2).map { SketchPoint(it[0].digitToInt().toFloat(),it[1].digitToInt().toFloat()) }
                }
                checkNotNull(shape(paths))
            }
        }
    }

    fun classify(ink: SketchInk): List<Guess> {
        val drawn = shape(ink) ?: return emptyList()
        fun distance(from: Shape,to: Shape): Float {
            var sum = 0f
            for (p in from.ink) sum += to.distance[p]
            return sum/from.ink.size
        }
        return examples.map { (word, variants) ->
            Guess(word,variants.minOf { distance(it,drawn)+distance(drawn,it) }*.5f)
        }.sortedBy { it.distance }.take(3)
    }
}
