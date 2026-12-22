package com.hiago.forja.data

import androidx.room.withTransaction

/**
 * Nomes de exercícios em português, do jeito que se fala nas academias do Brasil.
 *
 * O Hevy exporta os exercícios com o nome em inglês. A tabela liga cada nome do Hevy ao nome usado no Forja
 * (os que já vêm no app usam exatamente o nome de [Seed], para o histórico cair no mesmo exercício).
 * Nome que não está aqui, como o de um exercício criado pela pessoa, nunca é mudado.
 */
object ExerciseNames {
    data class Entry(val original: String, val name: String, val group: String)

    /** Uma linha por exercício: nome original = nome em português. */
    private val table = listOf(
        "Peito" to """
            Peck deck = Voador (peck deck)
            Butterfly (Pec Deck) = Voador (peck deck)
            Bench Press (Barbell) = Supino reto (barra)
            Bench Press (Dumbbell) = Supino reto (halteres)
            Bench Press (Cable) = Supino reto (polia)
            Bench Press (Smith Machine) = Supino reto (Smith)
            Bench Press - Wide Grip (Barbell) = Supino reto pegada aberta (barra)
            Feet Up Bench Press (Barbell) = Supino reto com pés elevados (barra)
            Incline Bench Press (Barbell) = Supino inclinado (barra)
            Incline Bench Press (Dumbbell) = Supino inclinado (halteres)
            Incline Bench Press (Smith Machine) = Supino inclinado (Smith)
            Incline Chest Press (Machine) = Supino inclinado (máquina)
            Decline Bench Press (Barbell) = Supino declinado (barra)
            Decline Bench Press (Dumbbell) = Supino declinado (halteres)
            Decline Bench Press (Machine) = Supino declinado (máquina)
            Decline Bench Press (Smith Machine) = Supino declinado (Smith)
            Chest Press (Machine) = Supino máquina
            Chest Press (Band) = Supino em pé (elástico)
            Iso-Lateral Chest Press (Machine) = Supino articulado (máquina)
            Floor Press (Barbell) = Supino no chão (barra)
            Floor Press (Dumbbell) = Supino no chão (halteres)
            Hex Press (Dumbbell) = Supino hexagonal (halteres)
            Dumbbell Squeeze Press = Supino com halteres unidos
            Plate Press = Supino com anilha
            Plate Squeeze (Svend Press) = Supino Svend (anilha)
            Chest Fly (Dumbbell) = Crucifixo (halteres)
            Chest Fly (Machine) = Crucifixo (máquina)
            Chest Fly (Band) = Crucifixo (elástico)
            Chest Fly (Suspension) = Crucifixo (fita de suspensão)
            Incline Chest Fly (Dumbbell) = Crucifixo inclinado (halteres)
            Decline Chest Fly (Dumbbell) = Crucifixo declinado (halteres)
            Seated Chest Flys (Cable) = Crucifixo sentado (polia)
            Single Arm Cable Crossover = Crossover unilateral (polia)
            Cable Fly Crossovers = Crossover (polia)
            Low Cable Fly Crossovers = Crossover na polia baixa
            Chest Dip = Paralelas (peito)
            Chest Dip (Assisted) = Paralelas para peito (assistida)
            Chest Dip (Weighted) = Paralelas para peito (com peso)
            Ring Dips = Paralelas nas argolas
            Push Up = Flexão de braço
            Push Up (Weighted) = Flexão de braço (com peso)
            Push Up - Close Grip = Flexão de braço fechada
            Knee Push Up = Flexão de braço com joelhos no chão
            Kneeling Push Up = Flexão de braço ajoelhado
            Incline Push Ups = Flexão de braço inclinada
            Decline Push Up = Flexão declinada (pés elevados)
            Clap Push Ups = Flexão de braço com palma
            One Arm Push Up = Flexão de braço com um braço só
            Ring Push Up = Flexão de braço nas argolas
            Plank Pushup = Flexão de braço saindo da prancha
            Around The World = Volta ao mundo (halteres)
            Pullover (Dumbbell) = Pullover (halter)
        """,
        "Costas" to """
            Pull Up = Barra fixa
            Pull Up (Assisted) = Barra fixa (assistida)
            Pull Up (Weighted) = Barra fixa (com peso)
            Pull Up (Band) = Barra fixa (elástico)
            Wide Pull Up = Barra fixa pegada aberta
            Kipping Pull Up = Barra fixa com impulso
            Negative Pull Up = Barra fixa negativa
            Scapular Pull Ups = Barra fixa escapular
            Ring Pull Up = Barra fixa nas argolas
            Sternum Pull up (Gironda) = Barra fixa no esterno (Gironda)
            Chin Up = Barra fixa supinada
            Chin-up (pegada supinada) = Barra fixa supinada
            Chin Up (Assisted) = Barra fixa supinada (assistida)
            Chin Up (Weighted) = Barra fixa supinada (com peso)
            Muscle Up = Muscle up na barra
            Dead Hang = Suspensão na barra
            Front Lever Hold = Alavanca frontal na barra
            Front Lever Raise = Elevação em alavanca frontal na barra
            Lat Pulldown (Cable) = Puxada frontal (polia)
            Lat Pulldown (Machine) = Puxada frontal (máquina)
            Lat Pulldown (Band) = Puxada frontal (elástico)
            Lat Pulldown - Close Grip (Cable) = Puxada frontal pegada fechada (polia)
            Reverse Grip Lat Pulldown (Cable) = Puxada frontal supinada (polia)
            Single Arm Lat Pulldown = Puxada frontal unilateral
            Kneeling Pulldown (band) = Puxada ajoelhado (elástico)
            Vertical Traction (Machine) = Puxada vertical (máquina)
            Iso-Lateral High Row (Machine) = Puxada articulada (máquina)
            Straight Arm Lat Pulldown (Cable) = Pulldown braços estendidos
            Rope Straight Arm Pulldown = Pulldown braços estendidos (corda)
            Pullover (Machine) = Pullover (máquina)
            Bent Over Row (Barbell) = Remada curvada (barra)
            Bent Over Row (Dumbbell) = Remada curvada (halteres)
            Bent Over Row (Band) = Remada curvada (elástico)
            Pendlay Row (Barbell) = Remada Pendlay (barra)
            Dumbbell Row = Remada unilateral (halter)
            Single Arm Cable Row = Remada unilateral (polia)
            Seated Cable Row - Bar Grip = Remada baixa com barra (polia)
            Seated Cable Row - Bar Wide Grip = Remada baixa pegada aberta (polia)
            Seated Cable Row - V Grip (Cable) = Remada baixa com triângulo (polia)
            Seated Row (Machine) = Remada baixa (máquina)
            Iso-Lateral Row (Machine) = Remada articulada (máquina)
            Iso-Lateral Low Row = Remada baixa articulada
            Low Row (Suspension) = Remada na fita de suspensão
            T Bar Row = Remada cavalinho
            Landmine Row = Remada na barra landmine
            Meadows Rows (Barbell) = Remada Meadows (barra)
            Gorilla Row (Kettlebell) = Remada gorila (kettlebell)
            Renegade Row (Dumbbell) = Remada renegada (halteres)
            Chest Supported Incline Row (Dumbbell) = Remada no banco inclinado (halteres)
            Inverted Row = Remada invertida
            Deadlift (Barbell) = Levantamento terra
            Deadlift (Dumbbell) = Levantamento terra (halteres)
            Deadlift (Band) = Levantamento terra (elástico)
            Deadlift (Smith Machine) = Levantamento terra (Smith)
            Deadlift (Trap bar) = Levantamento terra (barra hexagonal)
            Rack Pull = Levantamento terra parcial
            Back Extension (Hyperextension) = Extensão lombar no banco
            Back Extension (Weighted Hyperextension) = Extensão lombar no banco (com peso)
            Back Extension (Machine) = Extensão lombar (máquina)
            Superman = Super-homem (extensão lombar no chão)
        """,
        "Ombros" to """
            Overhead Press (Barbell) = Desenvolvimento (barra)
            Overhead Press (Dumbbell) = Desenvolvimento em pé (halteres)
            Overhead Press (Smith Machine) = Desenvolvimento (Smith)
            Shoulder Press (Dumbbell) = Desenvolvimento (halteres)
            Shoulder Press (Machine Plates) = Desenvolvimento articulado (máquina)
            Seated Overhead Press (Barbell) = Desenvolvimento sentado (barra)
            Seated Overhead Press (Dumbbell) = Desenvolvimento sentado (halteres)
            Seated Shoulder Press (Machine) = Desenvolvimento sentado (máquina)
            Standing Military Press (Barbell) = Desenvolvimento militar em pé (barra)
            Arnold Press (Dumbbell) = Desenvolvimento Arnold (halteres)
            Kettlebell Shoulder Press = Desenvolvimento (kettlebell)
            Push Press = Desenvolvimento com impulso das pernas
            Handstand Hold = Parada de mão
            Handstand Push Up = Flexão em parada de mão
            Pike Pushup = Flexão pike
            Lateral Raise (Dumbbell) = Elevação lateral (halteres)
            Lateral Raise (Cable) = Elevação lateral (polia)
            Lateral Raise (Machine) = Elevação lateral (máquina)
            Lateral Raise (Band) = Elevação lateral (elástico)
            Seated Lateral Raise (Dumbbell) = Elevação lateral sentado (halteres)
            Single Arm Lateral Raise (Cable) = Elevação lateral unilateral (polia)
            Front Raise (Dumbbell) = Elevação frontal (halteres)
            Front Raise (Barbell) = Elevação frontal (barra)
            Front Raise (Cable) = Elevação frontal (polia)
            Front Raise (Band) = Elevação frontal (elástico)
            Front Raise (Suspension) = Elevação frontal (fita de suspensão)
            Plate Front Raise = Elevação frontal (anilha)
            Overhead Plate Raise = Elevação frontal acima da cabeça (anilha)
            Chest Supported Y Raise (Dumbbell) = Elevação em Y no banco (halteres)
            Rear Delt Reverse Fly (Dumbbell) = Crucifixo inverso
            Reverse Fly (Dumbbell) = Crucifixo inverso (halteres)
            Rear Delt Reverse Fly (Cable) = Crucifixo inverso (polia)
            Rear Delt Reverse Fly (Machine) = Voador invertido (máquina)
            Chest Supported Reverse Fly (Dumbbell) = Crucifixo inverso no banco (halteres)
            Reverse Fly Single Arm (Cable) = Crucifixo inverso unilateral (polia)
            Band Pullaparts = Crucifixo inverso em pé (elástico)
            Face Pull = Face pull
            Upright Row (Barbell) = Remada alta (barra)
            Upright Row (Dumbbell) = Remada alta (halteres)
            Upright Row (Cable) = Remada alta (polia)
            Shoulder Extension = Extensão de ombros
            Shoulder Taps = Toque nos ombros em apoio
            Kettlebell Halo = Halo em volta da cabeça (kettlebell)
            Kettlebell Around the World = Volta ao mundo (kettlebell)
            Shrug (Dumbbell) = Encolhimento (halteres)
            Shrug (Barbell) = Encolhimento (barra)
            Shrug (Cable) = Encolhimento (polia)
            Shrug (Machine) = Encolhimento (máquina)
            Shrug (Smith Machine) = Encolhimento (Smith)
            Jump Shrug = Encolhimento com salto
        """,
        "Bíceps" to """
            Bicep Curl (Barbell) = Rosca direta (barra)
            Bicep Curl (Dumbbell) = Rosca alternada (halteres)
            Bicep Curl (Cable) = Rosca na polia
            Bicep Curl (Machine) = Rosca direta (máquina)
            Bicep Curl (Suspension) = Rosca direta (fita de suspensão)
            Bicep Curl (Band) = Rosca direta (elástico)
            EZ Bar Biceps Curl = Rosca direta (barra W)
            21s Bicep Curl = Rosca 21
            Hammer Curl (Dumbbell) = Rosca martelo
            Hammer Curl (Cable) = Rosca martelo (polia)
            Hammer Curl (Band) = Rosca martelo (elástico)
            Cross Body Hammer Curl = Rosca martelo cruzada
            Preacher Curl (Barbell) = Rosca Scott (barra)
            Preacher Curl (Dumbbell) = Rosca Scott (halter)
            Preacher Curl (Machine) = Rosca Scott (máquina)
            Preacher Curl (Cable) = Rosca Scott (polia)
            Concentration Curl = Rosca concentrada
            Spider Curl (Barbell) = Rosca spider (barra)
            Spider Curl (Dumbbell) = Rosca spider (halteres)
            Seated Incline Curl (Dumbbell) = Rosca no banco inclinado (halteres)
            Waiter Curl (Dumbbell) = Rosca garçom (halter)
            Drag Curl = Rosca arrastada
            Overhead Curl (Cable) = Rosca na polia alta
            Behind the Back Curl (Cable) = Rosca por trás do corpo (polia)
            Single Arm Curl (Cable) = Rosca unilateral (polia)
            Rope Cable Curl = Rosca na polia com corda
            Kettlebell Curl = Rosca direta (kettlebell)
            Plate Curl = Rosca direta (anilha)
            Pinwheel Curl (Dumbbell) = Rosca martelo cruzada (halteres)
            Zottman Curl (Dumbbell) = Rosca Zottman (halteres)
            Zottman Curl = Rosca Zottman
            Reverse Curl (Barbell) = Rosca inversa (barra)
            Reverse Curl (Dumbbell) = Rosca inversa (halteres)
            Reverse Curl (Cable) = Rosca inversa (polia)
            Reverse Grip Concentration Curl = Rosca concentrada inversa
            Behind the Back Bicep Wrist Curl (Barbell) = Rosca de punho por trás do corpo (barra)
            Seated Palms Up Wrist Curl = Rosca de punho sentado
            Seated Wrist Extension (Barbell) = Rosca de punho inversa sentado (barra)
            Wrist Roller = Rolo de punho
        """,
        "Tríceps" to """
            Bench Press - Close Grip (Barbell) = Supino fechado
            JM Press (Barbell) = Supino JM para tríceps (barra)
            Triceps Rope Pushdown = Tríceps pulley (corda)
            Triceps Pushdown = Tríceps pulley (barra)
            Triceps Pressdown = Tríceps pulley (polia)
            Single Arm Triceps Pushdown (Cable) = Tríceps pulley unilateral (polia)
            Single Arm Tricep Extension (Dumbbell) = Tríceps francês unilateral (halter)
            Triceps Extension (Dumbbell) = Tríceps francês (halteres)
            Triceps Extension (Barbell) = Tríceps francês (barra)
            Triceps Extension (Cable) = Tríceps francês (polia)
            Triceps Extension (Machine) = Tríceps (máquina)
            Triceps Extension (Suspension) = Tríceps na fita de suspensão
            Overhead Triceps Extension (Cable) = Tríceps francês na polia com corda
            One-Arm Cable Cross Body Triceps Extension = Tríceps cruzado unilateral (polia)
            Skullcrusher (Barbell) = Tríceps testa
            Skullcrusher (Dumbbell) = Tríceps testa (halteres)
            Triceps Kickback (Dumbbell) = Tríceps coice (halteres)
            Triceps Kickback (Cable) = Tríceps coice (polia)
            Triceps Dip = Paralelas (tríceps)
            Triceps Dip (Assisted) = Paralelas para tríceps (assistida)
            Triceps Dip (Weighted) = Paralelas para tríceps (com peso)
            Seated Dip Machine = Paralelas sentado (máquina)
            Bench Dip = Tríceps no banco
            Floor Triceps Dip = Tríceps no chão
            Diamond Push Up = Flexão diamante
        """,
        "Pernas" to """
            Hack machine = Agachamento hack
            Hack Squat (Machine) = Agachamento hack
            Hack Squat = Agachamento hack (barra)
            Squat (Barbell) = Agachamento livre
            Squat (Dumbbell) = Agachamento (halteres)
            Squat (Machine) = Agachamento (máquina)
            Squat (Smith Machine) = Agachamento (Smith)
            Squat (Suspension) = Agachamento (fita de suspensão)
            Squat (Band) = Agachamento (elástico)
            Squat (Bodyweight) = Agachamento (peso do corpo)
            Full Squat = Agachamento profundo
            Front Squat = Agachamento frontal
            Goblet Squat = Agachamento goblet (halter)
            Kettlebell Goblet Squat = Agachamento goblet (kettlebell)
            Sumo Squat = Agachamento sumô
            Sumo Squat (Barbell) = Agachamento sumô (barra)
            Sumo Squat (Dumbbell) = Agachamento sumô (halter)
            Sumo Squat (Kettlebell) = Agachamento sumô (kettlebell)
            Zercher Squat = Agachamento Zercher
            Box Squat (Barbell) = Agachamento na caixa (barra)
            Pause Squat (Barbell) = Agachamento com pausa (barra)
            Belt Squat (Machine) = Agachamento com cinto (máquina)
            Pendulum Squat (Machine) = Agachamento pêndulo (máquina)
            Sissy Squat (Weighted) = Agachamento sissy (com peso)
            Lateral Squat = Agachamento lateral
            Overhead Squat = Agachamento com barra acima da cabeça
            Pistol Squat = Agachamento em uma perna só
            Assisted Pistol Squats = Agachamento em uma perna só (assistido)
            Jump Squat = Agachamento com salto
            Squat Row = Agachamento com remada
            Landmine Squat and Press = Agachamento e empurrada na landmine
            Thruster (Barbell) = Thruster (barra)
            Thruster (Kettlebell) = Thruster (kettlebell)
            Wall Sit = Agachamento isométrico na parede
            Bulgarian Split Squat = Agachamento búlgaro
            Split Squat (Dumbbell) = Afundo parado (halteres)
            Lunge = Afundo
            Lunge (Barbell) = Afundo (barra)
            Lunge (Dumbbell) = Afundo (halteres)
            Reverse Lunge = Afundo para trás
            Reverse Lunge (Barbell) = Afundo para trás (barra)
            Reverse Lunge (Dumbbell) = Afundo para trás (halteres)
            Walking Lunge = Passada
            Walking Lunge (Dumbbell) = Passada (halteres)
            Lateral Lunge = Afundo lateral
            Curtsy Lunge (Dumbbell) = Afundo cruzado (halteres)
            Overhead Dumbbell Lunge = Afundo com halter acima da cabeça
            Jumping Lunge = Afundo com salto
            Step Up = Subida no banco
            Dumbbell Step Up = Subida no banco (halteres)
            Leg Press (Machine) = Leg press 45°
            Leg Press Horizontal (Machine) = Leg press horizontal
            Single Leg Press (Machine) = Leg press unilateral
            Leg Extension (Machine) = Cadeira extensora
            Single Leg Extensions = Cadeira extensora unilateral
            Lying Leg Curl (Machine) = Mesa flexora
            Seated Leg Curl (Machine) = Cadeira flexora
            Standing Leg Curls = Flexora em pé
            Nordic Hamstrings Curls = Flexora nórdica
            Glute Ham Raise = Elevação de glúteos e posteriores (GHR)
            Straight Leg Deadlift = Stiff
            Romanian Deadlift (Barbell) = Levantamento terra romeno (barra)
            Romanian Deadlift (Dumbbell) = Levantamento terra romeno (halteres)
            Single Leg Romanian Deadlift (Barbell) = Levantamento terra romeno unilateral (barra)
            Single Leg Romanian Deadlift (Dumbbell) = Levantamento terra romeno unilateral (halteres)
            Sumo Deadlift = Levantamento terra sumô
            Good Morning (Barbell) = Bom dia (barra)
            Cable Pull Through = Extensão de quadril entre as pernas (polia)
            Reverse Hyperextension = Hiperextensão reversa
            Hip Thrust = Elevação pélvica
            Hip Thrust (Barbell) = Elevação pélvica (barra)
            Hip Thrust (Machine) = Elevação pélvica (máquina)
            Hip Thrust (Smith Machine) = Elevação pélvica (Smith)
            Single Leg Hip Thrust = Elevação pélvica unilateral
            Single Leg Hip Thrust (Dumbbell) = Elevação pélvica unilateral (halter)
            Glute Bridge = Ponte de glúteo
            Single Leg Glute Bridge = Ponte de glúteo unilateral
            Partial Glute Bridge (Barbell) = Ponte de glúteo parcial (barra)
            Frog Pumps (Dumbbell) = Ponte de glúteo com pés unidos (halter)
            Glute Kickback (Machine) = Coice de glúteo (máquina)
            Glute Kickback on Floor = Coice de glúteo no chão
            Standing Cable Glute Kickbacks = Coice de glúteo em pé (polia)
            Rear Kick (Machine) = Coice de glúteo em pé (máquina)
            Hip Abduction (Machine) = Cadeira abdutora
            Hip Abduction (Cable) = Abdução de quadril (polia)
            Hip Adduction (Machine) = Cadeira adutora
            Hip Adduction (cable) = Adução de quadril (polia)
            Lateral Band Walks = Caminhada lateral para abdução (elástico)
            Lateral Leg Raises = Abdução de quadril deitado
            Clamshell = Abdução de quadril em concha
            Fire Hydrants = Abdução de quadril em quatro apoios
            Standing Calf Raise = Panturrilha em pé
            Standing Calf Raise (Machine) = Panturrilha em pé (máquina)
            Standing Calf Raise (Barbell) = Panturrilha em pé (barra)
            Standing Calf Raise (Dumbbell) = Panturrilha em pé (halteres)
            Standing Calf Raise (Smith) = Panturrilha em pé (Smith)
            Single Leg Standing Calf Raise = Panturrilha em pé unilateral
            Single Leg Standing Calf Raise (Machine) = Panturrilha em pé unilateral (máquina)
            Single Leg Standing Calf Raise (Dumbbell) = Panturrilha em pé unilateral (halter)
            Single Leg Standing Calf Raise (Barbell) = Panturrilha em pé unilateral (barra)
            Seated Calf Raise = Panturrilha sentado
            Calf Press (Machine) = Panturrilha no leg press
            Calf Extension (Machine) = Panturrilha (máquina)
        """,
        "Abdômen" to """
            Abdominal crunch = Abdominal supra
            Crunch = Abdominal supra
            Crunch (Weighted) = Abdominal supra (com peso)
            Crunch (Machine) = Abdominal (máquina)
            Cable Crunch = Abdominal na polia
            Decline Crunch = Abdominal declinado
            Decline Crunch (Weighted) = Abdominal declinado (com peso)
            Oblique Crunch = Abdominal oblíquo
            Reverse Crunch = Abdominal infra
            Bicycle Crunch = Abdominal bicicleta
            Bicycle Crunch Raised Legs = Abdominal bicicleta com pernas elevadas
            Sit Up = Abdominal completo
            Sit Up (Weighted) = Abdominal completo (com peso)
            Jackknife Sit Up = Abdominal canivete
            Jack Knife (Suspension) = Abdominal canivete (fita de suspensão)
            V Up = Abdominal em V
            Toe Touch = Abdominal tocando os pés
            Heel Taps = Abdominal tocando os calcanhares
            Elbow to Knee = Abdominal cotovelo no joelho
            Ab Scissors = Abdominal tesoura
            Flutter Kicks = Abdominal batendo pernas
            Toes to Bar = Elevação de pernas até a barra
            Ab Wheel = Abdominal com roda
            Hollow Rock = Abdominal canoa
            Dead Bug = Abdominal inseto morto
            Dragon Flag = Abdominal bandeira do dragão
            Dragonfly = Abdominal libélula
            L-Sit Hold = Abdominal isométrico em L
            Torso Rotation = Abdominal com rotação do tronco (máquina)
            Russian Twist (Bodyweight) = Abdominal com giro russo
            Russian Twist (Weighted) = Abdominal com giro russo (com peso)
            Cable Twist (Down to up) = Abdominal oblíquo de baixo para cima (polia)
            Cable Twist (Up to down) = Abdominal oblíquo de cima para baixo (polia)
            Cable Core Palloff Press = Abdominal antirrotação Pallof (polia)
            Landmine 180 = Abdominal com rotação na landmine
            Side Bend = Inclinação lateral do tronco
            Side Bend (Dumbbell) = Inclinação lateral do tronco (halter)
            Plank = Prancha
            Side Plank = Prancha lateral
            Reverse Plank = Prancha invertida
            Bird Dog = Perdigueiro (quatro apoios)
            Mountain Climber = Escalador
            Spiderman = Homem-aranha
            Lying Leg Raise = Elevação de pernas
            Hanging Leg Raise = Elevação de pernas na barra
            Leg Raise Parallel Bars = Elevação de pernas nas barras de apoio
            Lying Knee Raise = Elevação de joelhos deitado
            Hanging Knee Raise = Elevação de joelhos na barra
            Knee Raise Parallel Bars = Elevação de joelhos nas barras de apoio
        """,
        "Cardio" to """
            Treadmill = Esteira
            Running = Corrida
            Sprints = Corrida em tiros
            Walking = Caminhada
            Hiking = Caminhada em trilha
            Cycling = Bicicleta
            Spinning = Bicicleta de spinning
            Air Bike = Bicicleta de ar
            Elliptical Trainer = Elíptico
            Rowing Machine = Remo (máquina)
            Stair Machine (Floors) = Escada (andares)
            Stair Machine (Steps) = Escada (degraus)
            Climbing = Escalada
            Swimming = Natação
            Skating = Patinação
            Skiing = Esqui
            Snowboarding = Snowboard
            Boxing = Boxe
            Aerobics = Ginástica aeróbica
            HIIT = Treino intervalado (HIIT)
            Jump Rope = Pular corda
            Jumping Jack = Polichinelo
            High Knees = Corrida com joelhos altos
            High Knee Skips = Saltos com joelhos altos
            Battle Ropes = Corda naval
            Box Jump = Salto na caixa
            Lateral Box Jump = Salto lateral na caixa
            Frog Jumps = Salto do sapo
            Burpee = Burpee
            Burpee Over the Bar = Burpee sobre a barra
        """,
        "Outros" to """
            Clean = Metida ao peito
            Clean Pull = Tração da metida ao peito
            Clean and Jerk = Arremesso
            Clean and Press = Metida ao peito e empurrada
            Hang Clean = Metida ao peito suspensa
            Power Clean = Metida ao peito em pé
            Press Under = Entrada sob a barra
            Split Jerk = Arremesso com pernas afastadas
            Snatch = Arranco
            Hang Snatch = Arranco suspenso
            Power Snatch = Arranco em pé
            Dumbbell Snatch = Arranco (halter)
            Kettlebell Snatch = Arranco (kettlebell)
            Kettlebell Clean = Metida ao peito (kettlebell)
            Kettlebell High Pull = Tração alta (kettlebell)
            Kettlebell Swing = Balanço (kettlebell)
            Kettlebell Turkish Get Up = Levantamento turco (kettlebell)
            Deadlift High Pull = Levantamento terra com tração alta
            Farmers Walk = Caminhada do fazendeiro
            Sled Push = Empurrar trenó
            Ball Slams = Arremesso de bola no chão
            Wall Ball = Arremesso de bola na parede
            Lying Neck Curls = Fortalecimento de pescoço deitado
            Lying Neck Curls (Weighted) = Fortalecimento de pescoço deitado (com peso)
            Lying Neck Extension = Extensão de pescoço deitado
            Lying Neck Extension (Weighted) = Extensão de pescoço deitado (com peso)
            Downward Dog = Cachorro olhando para baixo
            Stretching = Alongamento
            Warm Up = Aquecimento
            Yoga = Ioga
            Pilates = Pilates
        """,
    )

    /** Equipamento entre parênteses no fim do nome, para as variações que não estão na tabela. */
    private val equipment = mapOf(
        "barbell" to "barra", "dumbbell" to "halteres", "cable" to "polia", "machine" to "máquina",
        "smith machine" to "Smith", "kettlebell" to "kettlebell", "band" to "elástico", "plate" to "anilha",
        "suspension" to "fita de suspensão", "bodyweight" to "peso do corpo", "weighted" to "com peso", "assisted" to "assistido",
    )

    val all: List<Entry> = table.flatMap { (group, lines) ->
        lines.trimIndent().lines().filter { it.isNotBlank() }.map { line ->
            val (original, name) = line.split(" = ", limit = 2)
            Entry(original.trim(), name.trim(), group)
        }
    }

    private fun key(s: String) = MuscleGuess.normalize(s).replace(Regex("\\s+"), " ").trim()

    private val byKey: Map<String, Entry> = all.associateBy { key(it.original) }

    private val suffix = Regex("^(.+) \\(([^()]+)\\)$")

    /** "shrug" -> "Encolhimento": o nome sem equipamento, tirado das variações que estão na tabela. */
    private val byBase: Map<String, Entry> = buildMap {
        for (e in all) {
            val (base, equip) = suffix.find(key(e.original))?.destructured ?: continue
            val name = e.name.removeSuffix(" (${equipment[equip] ?: continue})")
            if (name != e.name) putIfAbsent(base, e.copy(original = base, name = name))
        }
    }

    /** Nome em português e grupo muscular do exercício, ou null se o nome não é conhecido. */
    fun find(original: String): Entry? {
        val k = key(original)
        byKey[k]?.let { return it }
        val (base, equip) = suffix.find(k)?.destructured ?: return null
        val pt = equipment[equip] ?: return null
        val e = byBase[base] ?: return null
        return Entry(original, "${e.name} ($pt)", e.group)
    }

    /**
     * Passa para o português os nomes do catálogo. O exercício continua o mesmo (mesmo id), então séries, rotinas,
     * recordes, nota e descanso não mudam. Se já existe um exercício com o nome em português, os dois viram um só.
     * Devolve quantos exercícios mudaram.
     */
    suspend fun translateCatalog(db: ForjaDatabase): Int = db.withTransaction {
        val dao = db.dao()
        var changed = 0
        for (e in dao.allExercisesOnce()) {
            val pt = find(e.name) ?: continue
            if (pt.name == e.name) continue
            val other = dao.exerciseByName(pt.name)?.takeIf { it.id != e.id }
            if (other == null) {
                dao.updateExercise(e.copy(name = pt.name, muscleGroup = if (e.muscleGroup == "Outros") pt.group else e.muscleGroup))
            } else {
                val note = listOf(other.note, e.note).filter { it.isNotBlank() }.distinct().joinToString("\n")
                dao.updateExercise(other.copy(note = note, restSeconds = other.restSeconds ?: e.restSeconds))
                dao.moveSets(e.id, other.id)
                dao.moveRoutineItems(e.id, other.id)
                dao.deleteExercise(e)
            }
            changed++
        }
        changed
    }

    /** O mesmo para os exercícios excluídos do plano do Trainer, que são guardados pelo nome normalizado. */
    fun translateExcluded(names: Set<String>): Set<String> =
        names.map { n -> find(n)?.let { MuscleGuess.normalize(it.name) } ?: n }.toSet()
}
