package eu.tricht.gamesense.panel

import eu.tricht.gamesense.panel.Mini.Skin
import java.awt.*
import java.awt.geom.Path2D

/** Fixed faceplate details are rasterized along with the shell, never on the animation timer. */
internal object Ornaments {
    fun paint(g: Graphics2D, skin: Skin) {
        val tones = when (skin) {
            Skin.CHROME -> intArrayOf(0x091025, 0x4b5781, 0xecfcff, 0x8de6ff)
            Skin.STORE -> intArrayOf(0x091531, 0x243255, 0xfff7eb, 0x3bffbc)
            Skin.SEA -> intArrayOf(0x031537, 0x025d83, 0xdffeff, 0x6affeb)
            Skin.GOTHIC -> intArrayOf(0x210d25, 0x59173b, 0xffedc6, 0xf5b759)
            Skin.COZY -> intArrayOf(0x442232, 0x834136, 0xffecd5, 0xffbf71)
            Skin.BOOMBOX -> intArrayOf(0x170e1d, 0x55404b, 0xffe797, 0xffb423)
            else -> return
        }
        val art = g.create() as Graphics2D
        try {
            with(art) {
                setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
                val (dark, mid, ink, edge) = tones.map { Color(it) }
                fun Color.alpha(v:Int)=Color(red,green,blue,v)
                fun glow(x:Int,y:Int,r:Int,hue:Color) {
                    paint=RadialGradientPaint(x.toFloat(),y.toFloat(),r.toFloat(),
                        floatArrayOf(0f,1f),arrayOf(hue,hue.alpha(0)))
                    fillOval(x-r,y-r,r*2,r*2)
                }
                // Tint the housings independently of the art, display, pin and window controls.
                val enamel=when(skin){
                    Skin.SEA->Color(0x052066).alpha(129)
                    Skin.COZY->Color(0xffac4b).alpha(82)
                    Skin.BOOMBOX->Color(0x9d3517).alpha(69)
                    Skin.STORE->Color(0x04a3a9).alpha(52)
                    Skin.GOTHIC->Color(0x9e411c).alpha(53)
                    else->Color(0x428dff).alpha(46)
                }
                color=enamel
                fillRect(0,31,548,7)
                fillRect(0,38,17,81)
                fillRect(530,38,18,81)
                fillRect(0,119,548,5)
                fillRect(0,124,17,31)
                fillRect(531,124,17,31)
                fillRect(0,155,548,10)
                fillRect(0,207,548,12)
                val metal=LinearGradientPaint(0f,3f,0f,33f,
                    floatArrayOf(0f,.15f,.4f,.51f,.72f,.94f,1f),
                    arrayOf(ink,edge.darker(),ink,dark,mid,edge,ink))
                fun bevel(x:Int,y:Int,w:Int,h:Int,b:Int)=Polygon(
                    intArrayOf(x+b,x+w-b,x+w,x+w,x+w-b,x+b,x,x),
                    intArrayOf(y,y,y+b,y+h-b,y+h,y+h,y+h-b,y+b),8)
                val titleFrame=bevel(43,3,421,30,6)
                color=dark
                stroke=BasicStroke(2f)
                draw(titleFrame)
                paint=metal
                fill(titleFrame)
                paint=LinearGradientPaint(0f,5f,0f,31f,
                    floatArrayOf(0f,.45f,.48f,.87f,1f),arrayOf(mid,mid.darker(),dark,mid.darker().darker(),mid))
                fill(bevel(45,5,417,26,5))
                stroke=BasicStroke(.8f)
                color=dark
                draw(bevel(45,5,417,26,5))
                // The left panel ends in a sloped, brushed-metal shoulder.
                paint=GradientPaint(0f,7f,mid,0f,28f,dark)
                fillPolygon(intArrayOf(49,354,339,49,46,46),intArrayOf(6,6,30,30,26,10),6)
                color=ink.alpha(15)
                for(y in 7..29 step 2)drawLine(49,y,338,y)
                for(x in 350..358 step 4) {
                    paint=metal
                    fillPolygon(intArrayOf(x,x+2,x-11,x-13),intArrayOf(7,7,29,29),4)
                }
                // Reflected light at each end of the recessed lower trim.
                for (x in listOf(73,475)) {
                    glow(x,211,7,edge.alpha(120))
                    paint=GradientPaint(x-49f,0f,dark.alpha(0),x.toFloat(),0f,ink,true)
                    drawLine(x-49,211,x+49,211)
                }

                val label = "GameSense++  /  ${skin.title}"
                font = when (skin) {
                    Skin.GOTHIC -> Font("Georgia", Font.BOLD, 15)
                    Skin.COZY -> Font("Trebuchet MS", Font.BOLD, 15)
                    Skin.BOOMBOX, Skin.CHROME -> Font("Arial Black", Font.ITALIC, 14)
                    Skin.STORE -> Font("Bahnschrift",Font.BOLD,15)
                    else -> Font("Trebuchet MS", Font.BOLD, 15)
                }
                while (fontMetrics.stringWidth(label) > 283 && font.size > 9) font = font.deriveFont(font.size2D - 1)
                color = Color.BLACK
                drawString(label, 56, 24)
                paint=GradientPaint(0f,17f,ink,0f,25f,edge)
                drawString(label, 55, 23)

                fun star(x: Int, y: Int, size: Int) {
                    val axes = intArrayOf(0, 1, size, 1, 0, -1, -size, -1)
                    fillPolygon(IntArray(8) { x + axes[it] }, IntArray(8) { y + axes[(it + 2) % 8] }, 8)
                }
                fun gem(x: Int, y: Int, radius: Int) {
                    val p = Polygon(intArrayOf(x-radius,x,x+radius,x), intArrayOf(y,y-radius,y,y+radius), 4)
                    paint = GradientPaint(x.toFloat(), (y-radius).toFloat(), ink, x.toFloat(), y.toFloat(), Color(0xd60052), true)
                    fill(p)
                    color = edge
                    draw(p)
                }

                color = edge
                when (skin) {
                    Skin.CHROME -> {
                        val wing = Path2D.Double().apply {
                            moveTo(0.0, 5.0)
                            curveTo(18.0, -12.0, 21.0, 2.0, 48.0, -10.0)
                            quadTo(44.0, -4.0, 28.0, -2.0)
                            quadTo(35.0, 4.0, 49.0, 1.0)
                            quadTo(33.0, 10.0, 22.0, -1.0)
                            quadTo(11.0, -2.0, 20.0, 6.0)
                            lineTo(13.0, 4.0)
                            quadTo(11.0, 5.0, 6.0, 10.0)
                            closePath()
                        }
                        val saved = transform
                        glow(406,18,18,Color(0x5c54ff))
                        translate(406, 18)
                        paint = LinearGradientPaint(0f,-9f,0f,11f,
                            floatArrayOf(0f,.3f,.46f,.51f,.88f,1f),
                            arrayOf(mid,edge,ink,dark,edge,mid))
                        repeat(2) {
                            fill(wing)
                            draw(wing)
                            scale(-1.0, 1.0)
                        }
                        transform = saved
                        gem(406,18,10)
                        glow(406,17,10,edge)
                        color = ink
                        star(406, 15, 7)
                        star(368, 12, 4)
                        star(446, 22, 3)
                    }
                    Skin.STORE -> {
                        listOf(0xff8230, 0xfc3d54, 0x20e3a7).forEachIndexed { i, hue ->
                            color = Color(hue)
                            fillRect(357, 11 + i * 5, 98, 4)
                            color=ink.alpha(165)
                            drawLine(357,11+i*5,455,11+i*5)
                        }
                        color = dark
                        fillRoundRect(380, 7, 49, 22, 6, 6)
                        color = edge
                        drawRoundRect(380,7,49,22,6,6)
                        glow(405,17,15,edge.alpha(95))
                        color = ink
                        font = Font("Consolas", Font.BOLD, 14)
                        drawString("24/7", 389, 23)
                    }
                    Skin.SEA -> {
                        val oldClip=clip
                        clipRect(358,6,99,24)
                        for(x in 358..455 step 17){
                            paint=GradientPaint(0f,6f,edge.alpha(95),0f,30f,edge.alpha(0))
                            fillPolygon(intArrayOf(x,x+5,x-5,x-17),intArrayOf(6,6,30,30),4)
                        }
                        clip=oldClip
                        for ((x,y) in listOf(365 to 14, 396 to 21, 431 to 14)) {
                            glow(x+8,y,12,edge.alpha(85))
                            paint = GradientPaint(0f, y-4f, ink, 0f, y+4f, edge.darker())
                            fillOval(x, y-4, 16, 8)
                            fillPolygon(intArrayOf(x+14,x+21,x+21), intArrayOf(y,y-5,y+5), 3)
                            color = dark
                            fillOval(x+3, y-2, 2, 2)
                            color = ink
                            drawOval(x-5, y-4, 2, 2)
                            color=dark.alpha(170)
                            drawArc(x+2,y-5,6,9,-60,120)
                        }
                    }
                    Skin.GOTHIC -> {
                        // Rose window with leaded petals and paired lancets.
                        for(x in listOf(363,376,389,425,438,451)){
                            val y=if(x==376 || x==438)7 else 10
                            val arch=Path2D.Double().apply {
                                moveTo(x-5.0,28.0)
                                quadTo(x-6.0,14.0,x.toDouble(),y.toDouble())
                                quadTo(x+6.0,14.0,x+5.0,28.0)
                                closePath()
                            }
                            paint=GradientPaint(0f,9f,Color(0x301476),0f,26f,Color(0xc11d59))
                            fill(arch)
                            color=edge
                            draw(arch)
                            drawLine(x,15,x,28)
                            color=ink
                            star(x,19,4)
                        }
                        color=dark
                        fillOval(391,2,32,32)
                        paint=metal
                        drawOval(392,3,30,30)
                        val saved=transform
                        translate(407,18)
                        repeat(12){i->
                            color=if(i%2==0)Color(0xff3848) else Color(0x7e39de)
                            fillOval(-3,-13,6,10)
                            color=edge
                            drawOval(-3,-13,6,10)
                            rotate(Math.PI/6)
                        }
                        transform=saved
                        glow(407,18,9,edge)
                        color=ink
                        star(407,18,7)
                    }
                    Skin.COZY -> {
                        glow(374,18,16,edge.alpha(130))
                        color=ink
                        fillOval(366, 9, 18, 18)
                        color = mid
                        fillOval(372, 8, 15, 15)
                        color = edge
                        drawArc(387, -4, 69, 20, 180, 180)
                        for (x in 392..452 step 12) {
                            val y = 20 - (x-422)*(x-422)/150
                            glow(x,y,8,Color(255,176,76,210))
                            color = ink
                            fillOval(x-2,y-2,4,5)
                        }
                        star(362, 14, 3)
                        star(385, 24, 3)
                    }
                    Skin.BOOMBOX -> {
                        for (x in 354..444 step 10) {
                            color = if (x < 404) edge else Color(0xff4c58)
                            fillPolygon(intArrayOf(x,x+7,x+16,x+9), intArrayOf(25,25,11,11), 4)
                        }
                        for (x in listOf(386,422)) {
                            color = Color.BLACK
                            fillOval(x-12,6,24,24)
                            color = Color(0x695061)
                            for (r in 6..10 step 2) drawOval(x-r,18-r,2*r,2*r)
                            color=ink.alpha(105)
                            fillArc(x-10,8,20,20,95,32)
                            fillArc(x-10,8,20,20,275,32)
                            color = edge
                            fillOval(x-4,14,8,8)
                            color = dark
                            fillOval(x-1,17,2,2)
                        }
                    }
                    else -> Unit
                }

                // Mirror the inlays so the original corner mounts remain untouched.
                repeat(2) {
                    val rail=bevel(3,39,11,121,4)
                    paint=GradientPaint(3f,0f,edge,7f,0f,dark,true)
                    fill(rail)
                    color=dark
                    draw(rail)
                    color=ink.alpha(155)
                    drawLine(4,44,4,154)
                    color = edge
                    when (skin) {
                        Skin.CHROME -> {
                            paint = GradientPaint(3f,0f,mid,8f,0f,ink,true)
                            fillPolygon(intArrayOf(6,12,8,13,5), intArrayOf(39,75,73,139,103),5)
                            glow(8,74,9,edge)
                            color = ink
                            star(8, 74, 5)
                            star(9, 116, 4)
                        }
                        Skin.STORE -> for (y in 44..144 step 20) {
                            val hue=when((y-44)/20%3){0->Color(0xff8230);1->Color(0xff535f);else->edge}
                            glow(8,y+6,8,hue.alpha(175))
                            color=hue
                            fillRoundRect(6,y,5,13,3,3)
                            color=ink.alpha(200)
                            drawLine(7,y+1,7,y+11)
                        }
                        Skin.SEA -> for (y in 39..150 step 12) {
                            val r = 2 + y % 5
                            color=edge
                            drawOval(5,y+4,r,r)
                            color=ink
                            fillOval(6,y+5,1,1)
                        }
                        Skin.GOTHIC -> for (y in 48..148 step 25) {
                            color=edge
                            drawOval(4,y-9,8,18)
                            gem(8,y,5)
                            color=ink
                            fillOval(7,y-3,2,2)
                        }
                        Skin.COZY -> for (y in 47..152 step 21) {
                            glow(8,y,9,edge)
                            color=ink
                            star(8,y,5)
                        }
                        Skin.BOOMBOX -> for (y in 42..148 step 12) {
                            color = dark
                            fillRect(4,y,8,12)
                            color = edge
                            fillPolygon(intArrayOf(4,12,12,4), intArrayOf(y+6,y,y+5,y+11),4)
                        }
                        else -> Unit
                    }
                    translate(548, 0)
                    scale(-1.0, 1.0)
                }
            }
        } finally { art.dispose() }
    }
}
