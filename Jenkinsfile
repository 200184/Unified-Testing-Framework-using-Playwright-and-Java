// Jenkins declarative pipeline. All test logic lives in scripts/run-tests.sh (the orchestrator),
// so the same run can be reproduced locally with the same options.
//
// Requirements on the Jenkins agent:
//   - JDK 21 and Maven 3.9+ (tool names below must match Global Tool Configuration)
//   - Optional: a Chrome/Chromium binary, set UI_BROWSER_PATH on the agent for UI tests
//   - Plugins: Pipeline, Git, JUnit, Credentials Binding
//   - Credentials 'framework-master-key-dev', '-uat', '-prod' (Secret text), one per environment

pipeline {
    agent any

    tools {
        jdk 'JDK21'
        maven 'Maven3.9'
    }

    options {
        timestamps()
        timeout(time: 60, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20'))
    }

    parameters {
        choice(name: 'ENV_NAME', choices: ['dev', 'uat', 'prod'],
               description: 'Target environment. prod is read-only: only "read"-tagged tests run, and no data is written.')
        choice(name: 'SUITE', choices: ['all', 'core', 'ui', 'api', 'db', 'perf'],
               description: 'Which suite to run. "all" runs core, ui, api and db.')
        string(name: 'TAGS', defaultValue: '',
               description: 'JUnit tag expression, e.g. smoke, or "TC-001 | TC-002". Blank = everything.')
        string(name: 'BASE_URL', defaultValue: '',
               description: 'System under test, e.g. https://qa.example.com. Blank = embedded demo app.')
        booleanParam(name: 'RUN_PERF', defaultValue: false,
                     description: 'Also run the Gatling performance simulation after the selected suites.')
        string(name: 'PERF_USERS', defaultValue: '10', description: 'Virtual users for the performance run.')
        string(name: 'PERF_DURATION', defaultValue: '30', description: 'Performance run duration in seconds.')
    }

    environment {
        // The orchestrator reads these as defaults. Command-line flags would override them.
        SUITE = "${params.SUITE}"
        TAGS = "${params.TAGS}"
        BASE_URL = "${params.BASE_URL}"
        ENV_NAME = "${params.ENV_NAME}"
        RUN_PERF = "${params.RUN_PERF}"
        PERF_USERS = "${params.PERF_USERS}"
        PERF_DURATION = "${params.PERF_DURATION}"
    }

    stages {
        stage('Run tests') {
            steps {
                // One master key per environment, so a leaked dev key cannot decrypt prod passwords.
                // Create a "Secret text" credential for each: framework-master-key-dev, -uat, -prod.
                withCredentials([string(credentialsId: "framework-master-key-${params.ENV_NAME}",
                                        variable: 'FRAMEWORK_MASTER_KEY')]) {
                    sh 'chmod +x scripts/run-tests.sh && scripts/run-tests.sh'
                }
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml'
            archiveArtifacts artifacts: 'target/report/**, target/orchestrator/**, **/target/screenshots/**, **/target/traces/**, perf-tests/target/gatling/**',
                             allowEmptyArchive: true, fingerprint: false
        }
        success {
            echo 'All selected suites passed.'
        }
        failure {
            echo 'One or more suites failed. See the JUnit tab and target/orchestrator/summary.txt.'
        }
    }
}
