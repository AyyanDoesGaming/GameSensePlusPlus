package eu.tricht.gamesense.panel

import eu.tricht.gamesense.preferences
import java.awt.*
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI
import java.time.Instant
import javax.swing.*

internal object Reports {
    private val report by lazy { File(System.getenv("LOCALAPPDATA"),"GameSensePlus/last-error.txt") }
    fun enabled()=preferences.getBoolean("errorLog",false)
    fun enable(value:Boolean){preferences.putBoolean("errorLog",value)}
    internal fun summary(error:Throwable):String=buildString {
        appendLine("GameSense++ ${Release.version}   /   ${Instant.now()}")
        appendLine(error.javaClass.name)
        error.stackTrace.filter{it.className.startsWith("eu.tricht.gamesense.")}.take(12).forEach{
            appendLine("${it.className}.${it.methodName}  (line ${it.lineNumber})")
        }
    }
    fun install(){
        val prior=Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t,e ->
            if(enabled())runCatching {report.parentFile.mkdirs();report.writeText(summary(e))}
            if(prior!=null)prior.uncaughtException(t,e) else e.printStackTrace()
        }
    }
    fun open(owner:Component?){
        val panel=JPanel(BorderLayout(4,5))
        val check=JCheckBox("Save the most recent uncaught app error on this PC",enabled())
        check.addActionListener{enable(check.isSelected)}
        val body=JTextArea(10,49).apply{
            text=runCatching{report.readText()}.getOrDefault("GameSense++ ${Release.version}\n\nWhat happened?\n\nSteps to reproduce\n1. ")
            lineWrap=true;wrapStyleWord=true
        }
        val bar=JPanel(GridLayout(0,1,3,3))
        val buttons=JPanel(FlowLayout())
        buttons.add(JButton("Copy text").apply{addActionListener{
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(body.text),null)
        }})
        buttons.add(JButton("Clear local report").apply{addActionListener{
            if(!report.exists() || report.delete())body.text="" else JOptionPane.showMessageDialog(panel,"Could not remove the report.")
        }})
        buttons.add(JButton("Open GitHub Issues").apply{
            isEnabled=Release.repo.isNotBlank()
            addActionListener{runCatching{Desktop.getDesktop().browse(URI("https://github.com/${Release.repo}/issues/new"))}
                .onFailure{JOptionPane.showMessageDialog(panel,"Could not open the browser.")}}
        })
        bar.add(label("Nothing is uploaded. Remove private details before pasting into a public issue."))
        bar.add(buttons)
        panel.add(check,BorderLayout.NORTH);panel.add(JScrollPane(body));panel.add(bar,BorderLayout.SOUTH)
        XPDialog.show(owner,panel,"Feedback and error reports")
    }
}
