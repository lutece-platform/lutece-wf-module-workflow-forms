/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.forms.service.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryTypeHome;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.plugins.workflowcore.service.task.ITask;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.enterprise.inject.literal.NamedLiteral;
import jakarta.enterprise.inject.spi.CDI;

/**
 * The automatic edition task rewrites the whole answer: every value a checkbox held, every iteration of a repeatable group
 */
public class AutoUpdateRewritesEveryValueTest extends LuteceTestCase
{
    private static final int ID_TASK = 987661;
    private static final int ID_FORM = 10;
    private static final int ID_QUESTION = 7;
    private static final int ID_ENTRY_TYPE_RADIO = 1;
    private static final int ID_ENTRY_TYPE_CHECKBOX = 2;

    /**
     * A checkbox answer holding "a" and "b" holds "c" only once "c" is configured: every former value is replaced, not only the first one. Two
     * values configured on the same checkbox add up: "b" then "c" gives "b" and "c"
     */
    @Test
    public void testCheckboxAnswerGetsEveryValueReplaced( )
    {
        Question question = question( ID_ENTRY_TYPE_CHECKBOX, 0 );
        FormQuestionResponse questionResponse = questionResponse( question, "a", "b" );
        List<FormQuestionResponse> listResponses = new ArrayList<>( List.of( questionResponse ) );
        Set<FormQuestionResponse> setWritten = Collections.newSetFromMap( new IdentityHashMap<>( ) );

        List<FormQuestionResponse> listWritten = task( ).prepareQuestionResponses( configValue( question, "c" ), false, formResponse( ), listResponses,
                setWritten );

        assertEquals( 1, listWritten.size( ) );
        assertEquals( List.of( "c" ), values( questionResponse ) );
        assertSame( question.getEntry( ).getFields( ).get( 2 ), questionResponse.getEntryResponse( ).get( 0 ).getField( ) );

        question = question( ID_ENTRY_TYPE_CHECKBOX, 0 );
        questionResponse = questionResponse( question, "a" );
        listResponses = new ArrayList<>( List.of( questionResponse ) );
        setWritten = Collections.newSetFromMap( new IdentityHashMap<>( ) );
        task( ).prepareQuestionResponses( configValue( question, "b" ), false, formResponse( ), listResponses, setWritten );
        listWritten = task( ).prepareQuestionResponses( configValue( question, "c" ), false, formResponse( ), listResponses, setWritten );

        assertEquals( 0, listWritten.size( ) );
        assertEquals( List.of( "b", "c" ), values( questionResponse ) );
    }

    /**
     * A question of a repeatable group has one response per iteration: the configured value is written on every one of them
     */
    @Test
    public void testEveryIterationIsUpdated( )
    {
        FormQuestionResponse iterationFirst = questionResponse( question( ID_ENTRY_TYPE_RADIO, 0 ), "a" );
        FormQuestionResponse iterationSecond = questionResponse( question( ID_ENTRY_TYPE_RADIO, 1 ), "a" );
        List<FormQuestionResponse> listResponses = new ArrayList<>( List.of( iterationFirst, iterationSecond ) );

        List<FormQuestionResponse> listWritten = task( ).prepareQuestionResponses( configValue( iterationFirst.getQuestion( ), "b" ), false,
                formResponse( ), listResponses, Collections.newSetFromMap( new IdentityHashMap<>( ) ) );

        assertEquals( 2, listWritten.size( ) );
        assertEquals( List.of( "b" ), values( iterationFirst ) );
        assertEquals( List.of( "b" ), values( iterationSecond ) );
    }

    private static EditFormResponseAutoUpdateTask task( )
    {
        ITask task = CDI.current( ).select( ITask.class, NamedLiteral.of( "workflow-forms.editFormResponseAutoUpdateTask" ) ).get( );
        task.setId( ID_TASK );
        return (EditFormResponseAutoUpdateTask) task;
    }

    private static FormResponse formResponse( )
    {
        FormResponse formResponse = new FormResponse( );
        formResponse.setId( 5 );
        formResponse.setFormId( ID_FORM );
        return formResponse;
    }

    private static EditFormResponseConfigValue configValue( Question question, String strResponse )
    {
        Form form = new Form( );
        form.setId( ID_FORM );
        EditFormResponseConfigValue configValue = new EditFormResponseConfigValue( );
        configValue.setForm( form );
        configValue.setQuestion( question );
        configValue.setResponse( strResponse );
        return configValue;
    }

    /**
     * A question of the given entry type offering the choices "a", "b" and "c", at the given iteration
     */
    private static Question question( int nIdEntryType, int nIteration )
    {
        List<Field> listFields = new ArrayList<>( );
        for ( String strValue : List.of( "a", "b", "c" ) )
        {
            Field field = new Field( );
            field.setCode( IEntryTypeService.FIELD_ANSWER_CHOICE );
            field.setValue( strValue );
            listFields.add( field );
        }
        Entry entry = new Entry( );
        entry.setEntryType( EntryTypeHome.findByPrimaryKey( nIdEntryType ) );
        entry.setFields( listFields );
        Question question = new Question( );
        question.setId( ID_QUESTION );
        question.setCode( "rewrite_question" );
        question.setEntry( entry );
        question.setIterationNumber( nIteration );
        return question;
    }

    private static FormQuestionResponse questionResponse( Question question, String... values )
    {
        List<Response> listResponse = new ArrayList<>( );
        for ( String strValue : values )
        {
            Response response = new Response( );
            response.setEntry( question.getEntry( ) );
            response.setIterationNumber( question.getIterationNumber( ) );
            response.setResponseValue( strValue );
            listResponse.add( response );
        }
        FormQuestionResponse questionResponse = new FormQuestionResponse( );
        questionResponse.setQuestion( question );
        questionResponse.setIdFormResponse( 5 );
        questionResponse.setEntryResponse( listResponse );
        return questionResponse;
    }

    private static List<String> values( FormQuestionResponse questionResponse )
    {
        return questionResponse.getEntryResponse( ).stream( ).map( Response::getResponseValue ).collect( Collectors.toList( ) );
    }
}
