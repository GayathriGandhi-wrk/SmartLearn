-- ============================================================================
-- AI-Powered Student Performance Prediction & Personalized Learning System
-- DELTA SEED - Engineering & Technology departments
--
-- Adds the nine engineering branches to an ALREADY SEEDED database:
--   category 11 : Engineering & Technology
--   subjects 71-106  (departments matched to register.html)
--   topics   351-494
--
-- Safe to run more than once (idempotent). Mirrors the rows already present in
-- seed_base.sql, so a fresh install can simply run seed_base.sql instead.
--
-- Usage:
--   mysql -u root -p student_performance_db < database/seed_engineering.sql
--
-- NOTE: topics are created without questions. Until question data is authored,
-- these subjects show 0 questions.
-- ============================================================================

USE student_performance_db;

-- ============================ CATEGORIES ====================================
INSERT INTO categories (category_id, category_name) VALUES
(11, 'Engineering & Technology')
ON DUPLICATE KEY UPDATE category_name = VALUES(category_name);

-- ============================ SUBJECTS =====================================
INSERT INTO subjects (subject_id, category_id, subject_code, subject_name, department, credit_hours, description) VALUES
(71, 11, 'MECH101', 'Engineering Mechanics', 'Mechanical Engineering', 3.0, 'Statics and dynamics: force systems, equilibrium, friction, kinematics and kinetics.'),
(72, 11, 'MECH102', 'Thermodynamics', 'Mechanical Engineering', 3.0, 'Basic concepts, laws of thermodynamics, entropy and thermodynamic cycles.'),
(73, 11, 'MECH103', 'Strength of Materials', 'Mechanical Engineering', 3.0, 'Stress, strain, shear force, bending, torsion and failure theories.'),
(74, 11, 'MECH104', 'Manufacturing Processes', 'Mechanical Engineering', 3.0, 'Casting, welding, machining, CNC and additive manufacturing.'),
(75, 11, 'CIV101', 'Engineering Mechanics & Structural Analysis', 'Civil Engineering', 3.0, 'Force systems, trusses, shear force, bending moment and structural analysis.'),
(76, 11, 'CIV102', 'Surveying', 'Civil Engineering', 3.0, 'Chain, compass, levelling, theodolite, total station and GPS surveying.'),
(77, 11, 'CIV103', 'Concrete Technology', 'Civil Engineering', 3.0, 'Cement, aggregates, mix design, workability, curing and testing of concrete.'),
(78, 11, 'CIV104', 'Geotechnical Engineering', 'Civil Engineering', 3.0, 'Soil classification, permeability, consolidation, settlement and foundations.'),
(79, 11, 'EEE101', 'Circuit Theory', 'Electrical Engineering', 3.0, 'Network laws, mesh and nodal analysis, AC circuits, transients and resonance.'),
(80, 11, 'EEE102', 'Electrical Machines', 'Electrical Engineering', 3.0, 'Transformers, DC machines, induction motors and synchronous machines.'),
(81, 11, 'EEE103', 'Power Systems', 'Electrical Engineering', 3.0, 'Generation, transmission, distribution, faults, protection and stability.'),
(82, 11, 'EEE104', 'Control Systems', 'Electrical Engineering', 3.0, 'System modelling, transfer functions, time and frequency response and stability.'),
(83, 11, 'ECE101', 'Electronic Devices', 'Electronics Engineering', 3.0, 'Diodes, rectifiers, BJT, FET, MOSFET and optoelectronic devices.'),
(84, 11, 'ECE102', 'Digital Electronics', 'Electronics Engineering', 3.0, 'Number systems, logic gates, combinational and sequential circuits and memory.'),
(85, 11, 'ECE103', 'Analog Electronics', 'Electronics Engineering', 3.0, 'Amplifiers, op-amps, feedback, oscillators and active filters.'),
(86, 11, 'ECE104', 'Communication Systems', 'Electronics Engineering', 3.0, 'Signals, modulation, AM/FM, digital communication, wireless and antennas.'),
(87, 11, 'MTR101', 'Sensors & Actuators', 'Mechatronics Engineering', 3.0, 'Sensor fundamentals, transducers, signal conditioning, actuators and MEMS.'),
(88, 11, 'MTR102', 'Microcontrollers & Embedded Systems', 'Mechatronics Engineering', 3.0, 'Microcontroller architecture, interfacing, embedded C and real-time systems.'),
(89, 11, 'MTR103', 'Industrial Automation', 'Mechatronics Engineering', 3.0, 'PLC fundamentals, ladder logic, SCADA, HMI and robotic automation.'),
(90, 11, 'MTR104', 'Control Engineering', 'Mechatronics Engineering', 3.0, 'Open and closed loop control, PID, system modelling and digital control.'),
(91, 11, 'ROB101', 'Introduction to Robotics', 'Robotics Engineering', 3.0, 'Robot anatomy, kinematics, dynamics and trajectory planning.'),
(92, 11, 'ROB102', 'Robot Sensors & Vision', 'Robotics Engineering', 3.0, 'Range sensors, vision systems, image processing, SLAM and perception.'),
(93, 11, 'ROB103', 'Robot Programming & Control', 'Robotics Engineering', 3.0, 'Robot programming, motion control, AI in robotics and autonomous navigation.'),
(94, 11, 'ROB104', 'Drives & End Effectors', 'Robotics Engineering', 3.0, 'Robot drives, grippers, pneumatics, hydraulics and mobile robots.'),
(95, 11, 'CHE101', 'Chemical Process Principles', 'Chemical Engineering', 3.0, 'Units, material balance, energy balance and simultaneous balances.'),
(96, 11, 'CHE102', 'Fluid Mechanics & Heat Transfer', 'Chemical Engineering', 3.0, 'Fluid statics, flow measurement, conduction, convection and heat exchangers.'),
(97, 11, 'CHE103', 'Mass Transfer & Separation', 'Chemical Engineering', 3.0, 'Diffusion, distillation, absorption, extraction, drying and membranes.'),
(98, 11, 'CHE104', 'Chemical Reaction Engineering', 'Chemical Engineering', 3.0, 'Reaction kinetics, batch, CSTR, plug flow and catalytic reactor design.'),
(99, 11, 'AER101', 'Aerodynamics', 'Aerospace Engineering', 3.0, 'Conservation laws, airfoils, lift, drag, boundary layers and compressible flow.'),
(100, 11, 'AER102', 'Aircraft Structures', 'Aerospace Engineering', 3.0, 'Stress and strain, thin-walled structures, fatigue and composite materials.'),
(101, 11, 'AER103', 'Flight Mechanics', 'Aerospace Engineering', 3.0, 'Aircraft performance, stability, control, equations of motion and trim.'),
(102, 11, 'AER104', 'Propulsion', 'Aerospace Engineering', 3.0, 'Propulsion thermodynamics, jet engines, rockets, turbines and nozzles.'),
(103, 11, 'AUT101', 'Automotive Fundamentals', 'Automotive Engineering', 3.0, 'Vehicle layout, engine components, transmission and vehicle performance.'),
(104, 11, 'AUT102', 'Internal Combustion Engines', 'Automotive Engineering', 3.0, 'Engine cycles, fuel systems, combustion, emissions and turbocharging.'),
(105, 11, 'AUT103', 'Vehicle Dynamics', 'Automotive Engineering', 3.0, 'Tires, traction, suspension, steering, braking and ride and handling.'),
(106, 11, 'AUT104', 'Automotive Electricals & EVs', 'Automotive Engineering', 3.0, 'Batteries, charging, vehicle electronics, electric drives and hybrid vehicles.')
ON DUPLICATE KEY UPDATE
  category_id  = VALUES(category_id),
  subject_name = VALUES(subject_name),
  department   = VALUES(department),
  credit_hours = VALUES(credit_hours),
  description  = VALUES(description),
  is_active    = 1;

-- ============================ TOPICS =======================================
INSERT INTO topics (topic_id, subject_id, topic_name, difficulty_level, description, estimated_hours) VALUES
(351, 71, 'Force Systems & Equilibrium', 'BEGINNER', 'Resultants, moments and equilibrium of particles and rigid bodies.', 2),
(352, 71, 'Friction', 'BEGINNER', 'Laws of friction, inclined planes and wedge problems.', 2),
(353, 71, 'Kinematics of Particles', 'INTERMEDIATE', 'Rectilinear and curvilinear motion, projectiles and relative motion.', 3),
(354, 71, 'Kinetics & Work-Energy', 'ADVANCED', 'Newton''s laws, impulse-momentum, work-energy and power.', 3),
(355, 72, 'Basic Concepts & Zeroth Law', 'BEGINNER', 'Systems, properties, state, processes and temperature.', 2),
(356, 72, 'First Law of Thermodynamics', 'BEGINNER', 'Internal energy, enthalpy, work and heat in closed and open systems.', 2),
(357, 72, 'Second Law & Entropy', 'INTERMEDIATE', 'Kelvin-Planck and Clausius statements and entropy changes.', 3),
(358, 72, 'Thermodynamic Cycles', 'ADVANCED', 'Carnot, Rankine, Otto, Diesel and Brayton cycles.', 3),
(359, 73, 'Stress & Strain', 'BEGINNER', 'Normal and shear stress, strain, elasticity and Hooke''s law.', 2),
(360, 73, 'Shear Force & Bending Moment', 'INTERMEDIATE', 'Beams, shear force and bending moment diagrams.', 3),
(361, 73, 'Torsion of Shafts', 'INTERMEDIATE', 'Torsional stress, angle of twist and power transmission.', 3),
(362, 73, 'Columns & Failure Theories', 'ADVANCED', 'Euler buckling, slenderness ratio and failure criteria.', 3),
(363, 74, 'Casting & Molding', 'BEGINNER', 'Sand casting, patterns, gating and solidification.', 2),
(364, 74, 'Welding & Joining', 'INTERMEDIATE', 'Arc, gas and resistance welding and joint defects.', 3),
(365, 74, 'Machining & Lathe Operations', 'INTERMEDIATE', 'Turning, drilling, milling and tool geometry.', 3),
(366, 74, 'CNC & Additive Manufacturing', 'ADVANCED', 'CNC programming, G-code and 3D printing processes.', 3),
(367, 75, 'Forces & Equilibrium', 'BEGINNER', 'Coplanar forces, moments and support reactions.', 2),
(368, 75, 'Trusses & Frames', 'INTERMEDIATE', 'Method of joints and sections for plane trusses.', 3),
(369, 75, 'Shear Force & Bending Moment', 'INTERMEDIATE', 'Beam types, shear force and bending moment diagrams.', 3),
(370, 75, 'Structural Analysis', 'ADVANCED', 'Deflection, indeterminate structures and moment distribution.', 3),
(371, 76, 'Chain & Compass Surveying', 'BEGINNER', 'Ranging, chaining, bearings and traversing.', 2),
(372, 76, 'Levelling', 'BEGINNER', 'Dumpy level, reduction of levels and contouring.', 2),
(373, 76, 'Theodolite & Traversing', 'INTERMEDIATE', 'Angular measurement, traverse computations and corrections.', 3),
(374, 76, 'Total Station & GPS', 'ADVANCED', 'Electronic distance measurement, coordinates and GPS positioning.', 3),
(375, 77, 'Cement & Aggregates', 'BEGINNER', 'Types of cement, properties and aggregate grading.', 2),
(376, 77, 'Concrete Mix Design', 'INTERMEDIATE', 'Nominal and design mixes and water-cement ratio.', 3),
(377, 77, 'Workability & Curing', 'INTERMEDIATE', 'Slump test, compaction and curing methods.', 3),
(378, 77, 'Testing & Durability', 'ADVANCED', 'Compressive strength, NDT and durability of concrete.', 3),
(379, 78, 'Soil Classification', 'BEGINNER', 'Phase relationships, sieve analysis and classification systems.', 2),
(380, 78, 'Permeability & Seepage', 'INTERMEDIATE', 'Darcy''s law, permeability tests and flow nets.', 3),
(381, 78, 'Consolidation & Settlement', 'INTERMEDIATE', 'Consolidation theory, compressibility and settlement.', 3),
(382, 78, 'Foundation Design', 'ADVANCED', 'Shallow and deep foundations, bearing capacity and piles.', 3),
(383, 79, 'Ohm''s Law & Network Basics', 'BEGINNER', 'Voltage, current, resistance, series and parallel circuits.', 2),
(384, 79, 'Kirchhoff''s Laws & Mesh Analysis', 'BEGINNER', 'KVL, KCL, mesh and nodal analysis.', 2),
(385, 79, 'AC Circuits & Phasors', 'INTERMEDIATE', 'Sinusoids, impedance, power and three-phase systems.', 3),
(386, 79, 'Transient & Resonance', 'ADVANCED', 'RL, RC and RLC transients, resonance and network theorems.', 3),
(387, 80, 'Transformers', 'BEGINNER', 'Construction, EMF equation, losses and efficiency.', 2),
(388, 80, 'DC Machines', 'INTERMEDIATE', 'DC generators and motors, EMF and torque equations.', 3),
(389, 80, 'Induction Motors', 'INTERMEDIATE', 'Rotating fields, slip and torque-speed characteristics.', 3),
(390, 80, 'Synchronous Machines', 'ADVANCED', 'Alternators, synchronous motors and voltage regulation.', 3),
(391, 81, 'Generation & Load', 'BEGINNER', 'Power generation sources, load curves and demand.', 2),
(392, 81, 'Transmission Lines', 'INTERMEDIATE', 'Line parameters, performance and voltage regulation.', 3),
(393, 81, 'Distribution & Faults', 'INTERMEDIATE', 'Distribution systems and symmetrical fault analysis.', 3),
(394, 81, 'Protection & Stability', 'ADVANCED', 'Relays, circuit breakers, stability and load flow.', 3),
(395, 82, 'System Modeling', 'BEGINNER', 'Differential equations and Laplace transforms for systems.', 2),
(396, 82, 'Transfer Functions & Block Diagrams', 'INTERMEDIATE', 'Transfer functions, block reduction and signal flow graphs.', 3),
(397, 82, 'Time & Frequency Response', 'INTERMEDIATE', 'Step response, Bode plots and stability margins.', 3),
(398, 82, 'Stability & Compensators', 'ADVANCED', 'Routh-Hurwitz, root locus and lead-lag compensators.', 3),
(399, 83, 'Diodes & Rectifiers', 'BEGINNER', 'PN junction, diode characteristics and rectifier circuits.', 2),
(400, 83, 'BJT & Biasing', 'INTERMEDIATE', 'BJT operation, configurations and biasing methods.', 3),
(401, 83, 'FET & MOSFET', 'INTERMEDIATE', 'JFET and MOSFET characteristics and amplifier configurations.', 3),
(402, 83, 'Power & Optoelectronic Devices', 'ADVANCED', 'Thyristors, LEDs, photodiodes and solar cells.', 3),
(403, 84, 'Number Systems & Logic Gates', 'BEGINNER', 'Binary, Boolean algebra and basic gates.', 2),
(404, 84, 'Combinational Circuits', 'INTERMEDIATE', 'Adders, multiplexers, encoders and decoders.', 3),
(405, 84, 'Sequential Circuits & Flip-Flops', 'INTERMEDIATE', 'Latches, flip-flops, counters and registers.', 3),
(406, 84, 'Memory & Programmable Logic', 'ADVANCED', 'RAM, ROM, PLDs, FPGA and digital system design.', 3),
(407, 85, 'Amplifiers', 'BEGINNER', 'Small-signal amplifiers, gain and frequency response.', 2),
(408, 85, 'Op-Amp Fundamentals', 'INTERMEDIATE', 'Ideal op-amp, inverting and non-inverting configurations.', 3),
(409, 85, 'Feedback & Oscillators', 'INTERMEDIATE', 'Feedback topologies and RC and LC oscillators.', 3),
(410, 85, 'Filters & Signal Conditioning', 'ADVANCED', 'Active filters, Schmitt triggers and signal conditioning.', 3),
(411, 86, 'Signals & Modulation', 'BEGINNER', 'Signal types, spectra and need for modulation.', 2),
(412, 86, 'AM/FM', 'INTERMEDIATE', 'Amplitude and frequency modulation, transmitters and receivers.', 3),
(413, 86, 'Digital Communication', 'INTERMEDIATE', 'Sampling, PCM, digital modulation and error control.', 3),
(414, 86, 'Wireless & Antennas', 'ADVANCED', 'Antenna parameters, propagation and wireless systems.', 3),
(415, 87, 'Sensor Fundamentals', 'BEGINNER', 'Measurement, calibration and sensor characteristics.', 2),
(416, 87, 'Transducers & Signal Conditioning', 'INTERMEDIATE', 'Strain gauges, thermocouples and signal conditioning.', 3),
(417, 87, 'Actuators & Motors', 'INTERMEDIATE', 'DC, stepper and servo motors and drives.', 3),
(418, 87, 'MEMS & Smart Sensors', 'ADVANCED', 'Micro-sensors, MEMS fabrication and smart sensing.', 3),
(419, 88, 'Microcontroller Basics', 'BEGINNER', 'Architecture, memory and I/O of microcontrollers.', 2),
(420, 88, 'Interfacing & Peripherals', 'INTERMEDIATE', 'ADC, timers, serial and parallel interfacing.', 3),
(421, 88, 'Embedded C Programming', 'INTERMEDIATE', 'Embedded C, interrupts and register-level programming.', 3),
(422, 88, 'Real-Time Systems', 'ADVANCED', 'RTOS, scheduling and real-time constraints.', 3),
(423, 89, 'PLC Fundamentals', 'BEGINNER', 'PLC architecture, inputs, outputs and scanning.', 2),
(424, 89, 'Ladder Logic Programming', 'INTERMEDIATE', 'Ladder diagrams, timers, counters and logic.', 3),
(425, 89, 'SCADA & HMI', 'INTERMEDIATE', 'SCADA architecture, tags and HMI design.', 3),
(426, 89, 'Robotic Automation', 'ADVANCED', 'Automated cells, integration and industrial robots.', 3),
(427, 90, 'Open and Closed Loop Systems', 'BEGINNER', 'Feedback, set point and error concepts.', 2),
(428, 90, 'PID Controllers', 'INTERMEDIATE', 'Proportional, integral, derivative and tuning.', 3),
(429, 90, 'Modeling of Mechatronic Systems', 'INTERMEDIATE', 'System modeling and simulation of mechatronic systems.', 3),
(430, 90, 'Digital Control & Optimization', 'ADVANCED', 'Discrete control, z-transform and optimization.', 3),
(431, 91, 'Robot Anatomy & Classifications', 'BEGINNER', 'Links, joints, degrees of freedom and robot types.', 2),
(432, 91, 'Robot Kinematics', 'INTERMEDIATE', 'Forward and inverse kinematics and DH parameters.', 3),
(433, 91, 'Robot Dynamics', 'INTERMEDIATE', 'Lagrangian dynamics and equations of motion.', 3),
(434, 91, 'Trajectory Planning', 'ADVANCED', 'Joint and Cartesian trajectory planning.', 3),
(435, 92, 'Proximity & Range Sensors', 'BEGINNER', 'Ultrasonic, infrared and laser range sensors.', 2),
(436, 92, 'Vision Systems', 'INTERMEDIATE', 'Cameras, lenses and image acquisition.', 3),
(437, 92, 'Image Processing for Robotics', 'INTERMEDIATE', 'Filtering, segmentation and feature extraction.', 3),
(438, 92, 'SLAM & Perception', 'ADVANCED', 'Localization, mapping and sensor fusion.', 3),
(439, 93, 'Robot Programming Languages', 'BEGINNER', 'Teach pendant, lead-through and offline programming.', 2),
(440, 93, 'Path & Motion Control', 'INTERMEDIATE', 'Interpolation, path planning and control loops.', 3),
(441, 93, 'AI in Robotics', 'INTERMEDIATE', 'Machine learning and intelligent control in robotics.', 3),
(442, 93, 'Autonomous Navigation', 'ADVANCED', 'Localization, planning and obstacle avoidance.', 3),
(443, 94, 'Robot Drives', 'BEGINNER', 'Electric, hydraulic and pneumatic drives.', 2),
(444, 94, 'Grippers & End Effectors', 'INTERMEDIATE', 'Types of grippers and end effector selection.', 3),
(445, 94, 'Pneumatics & Hydraulics', 'INTERMEDIATE', 'Actuators, valves and circuits.', 3),
(446, 94, 'Humanoid & Mobile Robots', 'ADVANCED', 'Legged locomotion, wheels and humanoid design.', 3),
(447, 95, 'Units & Dimensions', 'BEGINNER', 'Unit systems, conversions and dimensional analysis.', 2),
(448, 95, 'Material Balance', 'BEGINNER', 'Material balance with and without reactions.', 2),
(449, 95, 'Energy Balance', 'INTERMEDIATE', 'Enthalpy, heat capacity and energy balances.', 3),
(450, 95, 'Simultaneous Balances', 'ADVANCED', 'Combined material and energy balances in processes.', 3),
(451, 96, 'Fluid Properties & Statics', 'BEGINNER', 'Viscosity, pressure and fluid statics.', 2),
(452, 96, 'Flow Measurement', 'INTERMEDIATE', 'Manometers, orifice and venturi meters.', 3),
(453, 96, 'Conduction & Convection', 'INTERMEDIATE', 'Fourier''s law, Newton''s law of cooling and coefficients.', 3),
(454, 96, 'Heat Exchangers', 'ADVANCED', 'LMTD, NTU and exchanger design.', 3),
(455, 97, 'Diffusion & Mass Transfer', 'BEGINNER', 'Fick''s law and molecular diffusion.', 2),
(456, 97, 'Distillation', 'INTERMEDIATE', 'Vapour-liquid equilibrium and distillation columns.', 3),
(457, 97, 'Absorption & Extraction', 'INTERMEDIATE', 'Gas absorption and liquid-liquid extraction.', 3),
(458, 97, 'Drying & Membranes', 'ADVANCED', 'Drying operations and membrane separation.', 3),
(459, 98, 'Reaction Kinetics', 'BEGINNER', 'Rate laws, order of reaction and rate constants.', 2),
(460, 98, 'Batch & CSTR', 'INTERMEDIATE', 'Batch reactor and continuous stirred tank reactor design.', 3),
(461, 98, 'Plug Flow Reactors', 'INTERMEDIATE', 'PFR design equations and performance comparison.', 3),
(462, 98, 'Catalysis & Reactor Design', 'ADVANCED', 'Catalytic reactions and reactor design.', 3),
(463, 99, 'Fluid Properties & Conservation', 'BEGINNER', 'Continuity, momentum and Bernoulli equations.', 2),
(464, 99, 'Airfoils & Lift', 'INTERMEDIATE', 'Airfoil geometry, lift coefficient and lift generation.', 3),
(465, 99, 'Drag & Boundary Layers', 'INTERMEDIATE', 'Skin friction, pressure drag and boundary layer theory.', 3),
(466, 99, 'Compressible Flow', 'ADVANCED', 'Mach number, shocks and compressible flow.', 3),
(467, 100, 'Stress & Strain', 'BEGINNER', 'Normal and shear stress, strain and material properties.', 2),
(468, 100, 'Thin Walled Structures', 'INTERMEDIATE', 'Shear flow and thin-walled sections.', 3),
(469, 100, 'Fatigue & Fracture', 'INTERMEDIATE', 'Fatigue life, S-N curves and fracture mechanics.', 3),
(470, 100, 'Composite Materials', 'ADVANCED', 'Fibre-reinforced composites and laminate theory.', 3),
(471, 101, 'Aircraft Performance', 'BEGINNER', 'Climb, cruise, range and endurance.', 2),
(472, 101, 'Stability & Control', 'INTERMEDIATE', 'Static stability, control surfaces and trim.', 3),
(473, 101, 'Equations of Motion', 'INTERMEDIATE', 'Rigid body equations and reference frames.', 3),
(474, 101, 'Flight Dynamics & Trim', 'ADVANCED', 'Dynamic stability modes and trim analysis.', 3),
(475, 102, 'Thermodynamics of Propulsion', 'BEGINNER', 'Thrust, efficiency and propulsion cycles.', 2),
(476, 102, 'Jet Engines', 'INTERMEDIATE', 'Turbojet, turbofan and turboprop engines.', 3),
(477, 102, 'Rocket Propulsion', 'INTERMEDIATE', 'Rocket equation, solid and liquid propellants.', 3),
(478, 102, 'Turbines & Nozzles', 'ADVANCED', 'Turbine and nozzle analysis and performance.', 3),
(479, 103, 'Vehicle Classification & Layout', 'BEGINNER', 'Vehicle types and chassis layout.', 2),
(480, 103, 'Engine Components', 'BEGINNER', 'Engine parts, systems and operation.', 2),
(481, 103, 'Transmission & Drivetrain', 'INTERMEDIATE', 'Clutch, gearbox, differential and drive types.', 3),
(482, 103, 'Vehicle Performance', 'ADVANCED', 'Power, torque, acceleration and fuel economy.', 3),
(483, 104, 'Engine Cycles', 'BEGINNER', 'Otto, diesel and dual cycles.', 2),
(484, 104, 'Fuel Systems', 'INTERMEDIATE', 'Carburettors and fuel injection systems.', 3),
(485, 104, 'Combustion & Emissions', 'INTERMEDIATE', 'Combustion process and emission control.', 3),
(486, 104, 'Turbocharging', 'ADVANCED', 'Turbochargers, superchargers and performance.', 3),
(487, 105, 'Tires & Traction', 'BEGINNER', 'Tire construction, friction and traction.', 2),
(488, 105, 'Suspension Systems', 'INTERMEDIATE', 'Suspension types, springs and dampers.', 3),
(489, 105, 'Steering & Braking', 'INTERMEDIATE', 'Steering geometry and braking systems.', 3),
(490, 105, 'Ride & Handling', 'ADVANCED', 'Vehicle ride comfort and handling dynamics.', 3),
(491, 106, 'Batteries & Charging', 'BEGINNER', 'Battery types, charging and management.', 2),
(492, 106, 'Vehicle Electronics', 'INTERMEDIATE', 'Sensors, ECUs and vehicle networks.', 3),
(493, 106, 'Electric Motors & Drives', 'INTERMEDIATE', 'Motor types and controls for EVs.', 3),
(494, 106, 'Hybrid & Autonomous Vehicles', 'ADVANCED', 'Hybrid powertrains and autonomous driving.', 3)
ON DUPLICATE KEY UPDATE
  difficulty_level = VALUES(difficulty_level),
  description      = VALUES(description),
  estimated_hours  = VALUES(estimated_hours);

-- ============================ VERIFICATION ==================================
SELECT category_id, category_name FROM categories WHERE category_id = 11;

SELECT department, COUNT(*) AS subjects
FROM subjects
WHERE department IN ('Mechanical Engineering', 'Civil Engineering', 'Electrical Engineering',
                     'Electronics Engineering', 'Mechatronics Engineering', 'Robotics Engineering',
                     'Chemical Engineering', 'Aerospace Engineering', 'Automotive Engineering')
GROUP BY department;

SELECT s.department, COUNT(t.topic_id) AS topics
FROM subjects s
JOIN topics t ON t.subject_id = s.subject_id
WHERE s.department IN ('Mechanical Engineering', 'Civil Engineering', 'Electrical Engineering',
                       'Electronics Engineering', 'Mechatronics Engineering', 'Robotics Engineering',
                       'Chemical Engineering', 'Aerospace Engineering', 'Automotive Engineering')
GROUP BY s.department;
