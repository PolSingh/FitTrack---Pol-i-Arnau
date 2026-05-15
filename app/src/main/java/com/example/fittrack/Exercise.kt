package com.fittrack.app.data.models

import java.io.Serializable

// Model que representa un exercici de la base de dades
// Serializable permet passar-lo entre Activities amb Intent
data class Exercise(
    val id: String = "",
    val name: String = "",
    val muscle: String = "",
    val equipment: String = "",
    val imageUrl: String = "",  // Imatge de mostra
    val videoUrl: String = "",  // Vídeo de demostració (MP4)
    val instructions: List<String> = emptyList()
) : Serializable

// Model que representa una sèrie dins d'un exercici
// Guardem el pes i les reps anteriors per mostrar-les com a referència
data class WorkoutSet(
    val setNumber: Int = 1,
    var weightKg: Float = 0f,
    var reps: Int = 0,
    var completed: Boolean = false,
    var previousWeightKg: Float = 0f,
    var previousReps: Int = 0
) : Serializable

// Model que agrupa un exercici amb les seves sèries i notes
data class WorkoutExercise(
    val exercise: Exercise = Exercise(),
    val sets: MutableList<WorkoutSet> = mutableListOf(WorkoutSet()),
    var notes: String = ""
) : Serializable

// Model que representa un entrenament complet guardat a Firestore
data class Workout(
    val id: String = "",
    val userId: String = "",
    val username: String = "",
    val name: String = "",
    val exercises: List<WorkoutExercise> = emptyList(),
    val durationSeconds: Long = 0,
    val volumeKg: Float = 0f,
    val totalSets: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val photoUrl: String = "",
    val likes: Int = 0,
    val comments: Int = 0
) : Serializable

// Base de dades d'exercicis guardada directament al codi (hardcoded)
// En una app real aquests dades vindrien de Firestore o d'una API
object ExerciseDatabase {
    val all = listOf(
        Exercise("1", "Press de Banca", "Pit", "Barra", "", "", listOf("Estira't al banc pla, amb els peus ben recolzats a terra per estabilitat.", "Agafa la barra amb una separació lleugerament superior a l'amplada de les espatlles.", "Baixa la barra de forma controlada fins que toqui suaument la part inferior del pit.", "Empeny la barra cap amunt explosivament fins estirar els braços, sense bloquejar completament els colzes.")),
        Exercise("2", "Sentadilla", "Quàdriceps", "Barra", "", "", listOf("Col·loca la barra sobre la part superior de l'esquena (trapezis) i separa els peus a l'amplada de les espatlles.", "Mantingues el pit alt, l'esquena recta i la mirada al capdavant.", "Baixa els malucs cap enrere i cap avall, com si t'anéssis a seure en una cadira, fins que les cuixes estiguin paral·leles al terra.", "Empeny amb força des dels talons per tornar a la posició inicial.")),
        Exercise("3", "Dominades", "Esquena", "Barra de dominades", "", "", listOf("Penja't de la barra amb una agafada prona (palmes cap endavant), lleugerament més ampla que les espatlles.", "Tiba el core i tira dels colzes cap avall i cap enrere per elevar el cos.", "Continua pujant fins que la barbeta superi el nivell de la barra.", "Baixa de forma controlada fins a estendre completament els braços abans de la següent repetició.")),
        Exercise("4", "Curl de Bíceps (Mancuerna)", "Bíceps", "Mancuerna", "", "", listOf("Posa't dret amb una manuella a cada mà, braços estesos al llarg del cos i les palmes mirant endavant.", "Mantingues els colzes enganxats als costats i no balancegis l'esquena.", "Contrau els bíceps per aixecar les manuelles cap a les espatlles.", "Baixa les manuelles lentament fins a la posició inicial, controlant el pes en tot moment.")),
        Exercise("5", "Extensió de Tríceps (Politja)", "Tríceps", "Màquina", "", "", listOf("Col·loca't davant la politja alta i agafa la corda o barra amb les palmes mirant cap avall.", "Enganxa els colzes a les costelles i mantingues-los fixos durant tot el moviment.", "Estira els braços cap avall empenyent el pes fins a bloquejar lleugerament els colzes.", "Torna a la posició inicial de forma lenta i controlada, permetent que l'avantbraç pugi fins al pit.")),
        Exercise("6", "Remo amb Barra", "Esquena", "Barra", "", "", listOf("Inclina el tors cap endavant a uns 45 graus, mantenint l'esquena completament recta.", "Agafa la barra amb les mans a l'amplada de les espatlles.", "Tira de la barra cap a l'abdomen, portant els colzes cap al sostre i estrenyent els omòplats.", "Baixa la barra lentament estirant completament els braços i la musculatura de l'esquena.")),
        Exercise("7", "Press Militar", "Espatlles", "Barra", "", "", listOf("Dempeus o assegut en un banc amb suport per l'esquena, agafa la barra a l'alçada de les clavícules.", "Tiba fort l'abdomen i els glutis per estabilitzar el cos.", "Empeny la barra verticalment per sobre del cap fins a estendre els braços completament.", "Baixa la barra lentament i de manera controlada fins a l'alçada de les clavícules de nou.")),
        Exercise("8", "Elevació Lateral (Mancuerna)", "Espatlles", "Mancuerna", "", "", listOf("Dempeus amb una manuella a cada mà, recolzades als laterals de les cuixes.", "Mantén una lleugera flexió als colzes i l'esquena recta.", "Aixeca els braços cap als costats fins que les manuelles arribin a l'alçada de les espatlles.", "Baixa els braços lentament, resistint el pes durant tot el recorregut descendent.")),
        Exercise("9", "Hip Thrust", "Glutis", "Barra", "", "", listOf("Sec a terra amb l'esquena recolzada en un banc ferm i col·loca una barra sobre els malucs (fes servir un coixinet).", "Planta els peus a terra a l'amplada de les espatlles, assegurant que els genolls formin un angle de 90 graus en pujar.", "Empeny explosivament amb els malucs cap amunt fins que el cos formi una línia recta des de les espatlles fins als genolls.", "Contrau els glutis al màxim durant un segon abans de baixar els malucs controladament.")),
        Exercise("10", "Premsa de Cames", "Quàdriceps", "Màquina", "", "", listOf("Asseu-te a la màquina i col·loca els peus a la plataforma amb una separació mitjana.", "Treu l'assegurança i baixa el pes flexionant els genolls lentament fins que formin un angle de 90 graus.", "Evita que els genolls s'ajuntin cap a l'interior durant el descens.", "Empeny amb tota la planta del peu per estendre les cames, evitant bloquejar bruscament els genolls al final.")),
        Exercise("11", "Curl Femoral (Màquina)", "Isquiotibials", "Màquina", "", "", listOf("Estira't de bocaterrosa a la màquina o asseu-te segons el model, ajustant el corró darrere dels turmells.", "Agafa les nanses per estabilitzar la part superior del cos.", "Flexiona els genolls arrossegant el pes cap als glutis amb força.", "Estira les cames de manera suau i controlada, mantenint la tensió constant en els isquiotibials.")),
        Exercise("12", "Cables Cruzados", "Pit", "Màquina", "", "", listOf("Posa't al centre de l'estació de politges amb un cable a cada mà, donant un pas endavant per estabilitat.", "Mantingues el pit amunt i una lleugera flexió als colzes.", "Porta les mans cap endavant i cap al centre en un moviment d'abraçada, estrenyent el pit al final.", "Obre els braços lentament, sentint l'estirament al pit abans de la següent repetició.")),
        Exercise("13", "Lat Pulldown", "Esquena", "Màquina", "", "", listOf("Asseu-te a la màquina i fixa els genolls sota els coixinets.", "Agafa la barra ampla de dalt amb les palmes cap endavant.", "Inclina't lleugerament cap enrere, treu pit i tira de la barra cap a la part superior del teu pit.", "Estira els braços amunt controladament per obtenir un bon estirament dels dorsals.")),
        Exercise("14", "Planxa", "Core", "Pes corporal", "", "", listOf("Col·loca't a terra recolzat sobre els avantbraços i la punta dels peus.", "Assegura't que els colzes estiguin just a sota de les espatlles.", "Activa fortament l'abdomen i els glutis perquè el cos formi una línia completament recta i rígida.", "Mantén la posició respirant profundament i evitant que la zona lumbar s'enfonsi.")),
        Exercise("15", "Curl de Pierna Sentado", "Isquiotibials", "Màquina", "", "", listOf("Ajusta el suport per a l'esquena i el corró perquè quedi just per sobre dels teus talons.", "Subjecta fortament les nanses de la màquina per no aixecar el cos de la cadira.", "Empeny el corró cap a sota i cap enrere fins a la màxima flexió.", "Retorna el pes lentament a la posició inicial per treballar la fase excèntrica.")),
        Exercise("16", "Curl Martell (Mancuerna)", "Bíceps", "Mancuerna", "", "", listOf("Dempeus amb una manuella a cada mà i agafada neutra (palmes mirant-se entre elles).", "Mantén l'esquena recta, el core ferm i els colzes enganxats als costats del cos.", "Contrau el bíceps braquial i el braquioradial per pujar el pes fins gairebé tocar l'espatlla.", "Descendeix el pes de forma completament controlada per maximitzar la tensió muscular.")),
        Exercise("17", "Extensió de Cames", "Quàdriceps", "Màquina", "", "", listOf("Ajusta el seient i el corró perquè aquest últim quedi sobre els empenyes dels peus.", "Assegura't que el genoll coincideixi amb l'eix de rotació de la màquina.", "Estén les cames fins a bloquejar lleugerament els genolls i contrau fortament els quàdriceps a la part alta.", "Baixa el pes de manera suau sense deixar que les plaques colpegin a la base.")),
        Exercise("18", "Press Inclinat (Mancuerna)", "Pit", "Mancuerna", "", "", listOf("Ajusta el banc a una inclinació d'entre 30 i 45 graus per enfocar el pit superior.", "Agafa una manuella amb cada mà, recolza l'esquena plana i arqueja lleugerament el pit.", "Baixa les manuelles de manera controlada als costats de la part alta del pit, sentint l'estirament.", "Empeny el pes de forma explosiva cap al sostre en línia recta, sense arribar a tocar les manuelles a dalt.")),
        Exercise("19", "Fondos de Tríceps", "Tríceps", "Pes corporal", "", "", listOf("Agafa't a unes barres paral·leles o recolza les mans a la vora d'un banc darrere teu.", "Mantingues el tors el més vertical possible si vols enfocar el treball en els tríceps.", "Flexiona els colzes apuntant cap enrere i baixa fins que els braços formin un angle de 90 graus.", "Empeny amb força exclusivament amb els tríceps per estendre els braços i tornar a dalt.")),
        Exercise("20", "Elevació de Panxells", "Panxells", "Màquina", "", "", listOf("Col·loca't a la màquina de panxells dempeus, amb els suports sobre les espatlles.", "Posa només la meitat davantera del peu a l'esglaó per permetre que el taló pugui baixar.", "Baixa els talons tant com puguis per aconseguir un estirament profund del panxell.", "Aixeca els talons explosivament fins a posar-te de puntetes i mantén la contracció al punt més alt.")),
        Exercise("21", "Russian Twist", "Core", "Pes corporal", "", "", listOf("Seu a terra, inclina lleugerament el tors cap enrere i aixeca els peus uns centímetres del terra per mantenir l'equilibri.", "Si pots, agafa un pes, una pilota mèdica o un disc amb les dues mans.", "Gira les espatlles i el tors cap a la dreta, apropant les mans a terra per fora del maluc.", "Gira de forma fluida i controlada cap a l'esquerra, mantenint l'abdomen constantment en tensió.")),
        Exercise("22", "Pes Mort Romanès", "Isquiotibials", "Barra", "", "", listOf("Dempeus amb la barra agafada a l'amplada de les espatlles i una lleugeríssima flexió de genolls.", "Mantingues l'esquena totalment recta i el pit alt en tot moment.", "Empeny els malucs enrere al màxim mentre baixes la barra fregant les cames, fins a notar una gran tensió als isquiotibials.", "Retorna a dalt empenyent els malucs endavant i estrenyent els glutis amb força en completar el moviment.")),
        Exercise("23", "Sentadilla Búlgara", "Quàdriceps", "Mancuerna", "", "", listOf("Col·loca't d'esquena a un banc i recolza l'empenya del peu del darrere sobre ell.", "Dona un pas endavant amb la cama que treballarà; agafa manuelles si vols afegir intensitat.", "Baixa flexionant el genoll davanter fins que la cuixa quedi paral·lela a terra, mantenint el tors dret.", "Empeny fortament amb el taló davanter per tornar a la posició vertical.")),
        Exercise("24", "Face Pull (Politja)", "Espatlles", "Màquina", "", "", listOf("Col·loca la politja a l'altura dels ulls i utilitza un accessori de corda.", "Agafa un extrem de la corda amb cada mà (agafada prona o neutra) i fes un parell de passos endarrere per generar tensió.", "Tira de la corda cap a la cara, obrint els colzes cap enfora i cap amunt.", "Al final del moviment estreny fortament els deltoides posteriors i els músculs de l'esquena alta abans de tornar lentament.")),
        Exercise("25", "Abdominals (Crunch)", "Core", "Pes corporal", "", "", listOf("Estira't de panxa enlaire, flexiona els genolls i planta els peus a terra fermament.", "Posa les mans als costats del cap o creuades al pit, evitant tirar del coll.", "Contrau l'abdomen per elevar només les espatlles i la part alta de l'esquena del terra.", "Baixa lentament resistint el moviment, sense deixar que les espatlles descansin totalment a terra abans de la següent repetició."))
    )

    // Llistes per filtrar exercicis per grup muscular i equipament
    val muscles = listOf("Tots els músculs", "Pit", "Esquena", "Quàdriceps", "Isquiotibials", "Glutis", "Espatlles", "Bíceps", "Tríceps", "Core", "Panxells")
    val equipment = listOf("Tot Equipament", "Barra", "Mancuerna", "Màquina", "Pes corporal", "Barra de dominades")
}